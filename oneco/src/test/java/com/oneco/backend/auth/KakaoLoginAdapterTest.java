package com.oneco.backend.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import com.oneco.backend.auth.application.SocialSubject;
import com.oneco.backend.auth.application.dto.VerifiedSocialProfile;
import com.oneco.backend.auth.domain.oauth.KakaoErrorCode;
import com.oneco.backend.auth.domain.oauth.SocialProvider;
import com.oneco.backend.auth.infrastructure.oauth.kakao.KakaoLoginAdapter;
import com.oneco.backend.auth.infrastructure.oauth.kakao.client.KakaoOAuthClient;
import com.oneco.backend.auth.infrastructure.oauth.kakao.config.KakaoOAuthProperties;
import com.oneco.backend.auth.infrastructure.oauth.kakao.dto.KakaoTokenResponse;
import com.oneco.backend.auth.infrastructure.oauth.kakao.oidc.AudienceValidator;
import com.oneco.backend.global.exception.BaseException;

class KakaoLoginAdapterTest {

	private final KakaoOAuthClient client = mock(KakaoOAuthClient.class);
	private final JwtDecoder decoder = mock(JwtDecoder.class);
	private final KakaoLoginAdapter adapter = new KakaoLoginAdapter(new KakaoOAuthProperties(), client, decoder);

	@Test
	void verify_mapsOnlyTheVerifiedKakaoProfile() {
		mockTokenExchange("id-token");
		Jwt jwt = Jwt.withTokenValue("id-token")
			.header("alg", "RS256")
			.subject("kakao-id")
			.claim("nickname", "nickname")
			.claim("picture", "https://images.example/avatar")
			.build();
		when(decoder.decode("id-token")).thenReturn(jwt);

		assertEquals(new VerifiedSocialProfile(new SocialSubject(SocialProvider.KAKAO, "kakao-id"),
			"nickname", "https://images.example/avatar"), adapter.verify("code"));
	}

	@Test
	void verify_preservesOidcErrorOnDecoderRejection() {
		mockTokenExchange("id-token");
		when(decoder.decode("id-token")).thenThrow(new JwtException("invalid signature"));

		BaseException exception = assertThrows(BaseException.class, () -> adapter.verify("code"));

		assertEquals(KakaoErrorCode.OIDC_AUTH_FAILED.getCode(), exception.getCode());
	}

	@ParameterizedTest
	@NullAndEmptySource
	void verify_rejectsMissingIdTokenBeforeCallingDecoder(String idToken) {
		mockTokenExchange(idToken);

		BaseException exception = assertThrows(BaseException.class, () -> adapter.verify("code"));

		assertEquals(KakaoErrorCode.OIDC_AUTH_FAILED.getCode(), exception.getCode());
		verifyNoInteractions(decoder);
	}

	@Test
	void audienceValidatorRequiresTheConfiguredClientId() {
		AudienceValidator validator = new AudienceValidator("client-id");
		Jwt.Builder token = Jwt.withTokenValue("token").header("alg", "RS256").subject("kakao-id");

		assertTrue(validator.validate(token.build()).hasErrors());
		assertTrue(validator.validate(token.audience(List.of("different-client")).build()).hasErrors());
		assertFalse(validator.validate(token.audience(List.of("different-client", "client-id")).build()).hasErrors());
	}

	private void mockTokenExchange(String idToken) {
		when(client.requestAccessToken("code"))
			.thenReturn(new KakaoTokenResponse("access", "refresh", 60L, "Bearer", idToken, "openid"));
	}
}
