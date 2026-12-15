package com.oneco.backend.auth.infrastructure.oauth.kakao;

import java.net.URI;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import com.oneco.backend.auth.application.SocialSubject;
import com.oneco.backend.auth.application.dto.VerifiedSocialProfile;
import com.oneco.backend.auth.application.port.out.SocialLoginPort;
import com.oneco.backend.auth.domain.oauth.KakaoErrorCode;
import com.oneco.backend.auth.domain.oauth.SocialProvider;
import com.oneco.backend.auth.infrastructure.oauth.kakao.client.KakaoOAuthClient;
import com.oneco.backend.auth.infrastructure.oauth.kakao.config.KakaoOAuthProperties;
import com.oneco.backend.global.exception.BaseException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class KakaoLoginAdapter implements SocialLoginPort {

	private final KakaoOAuthProperties properties;
	private final KakaoOAuthClient client;
	private final JwtDecoder kakaoIdTokenDecoder;

	@Override
	public URI authorizationUri(String state) {
		return UriComponentsBuilder.fromUriString(properties.getBaseUrl())
			.path("/oauth/authorize")
			.queryParam("response_type", "code")
			.queryParam("client_id", properties.getClientId())
			.queryParam("redirect_uri", properties.getRedirectUri())
			.queryParam("scope", "openid profile_nickname profile_image")
			.queryParam("state", state)
			.build()
			.encode()
			.toUri();
	}

	@Override
	public VerifiedSocialProfile verify(String authorizationCode) {
		String idToken = client.requestAccessToken(authorizationCode).idToken();
		if (idToken == null || idToken.isBlank()) {
			throw BaseException.from(KakaoErrorCode.OIDC_AUTH_FAILED);
		}

		try {
			Jwt jwt = kakaoIdTokenDecoder.decode(idToken);
			return new VerifiedSocialProfile(new SocialSubject(SocialProvider.KAKAO, jwt.getSubject()),
				jwt.getClaimAsString("nickname"), jwt.getClaimAsString("picture"));
		} catch (JwtException exception) {
			throw BaseException.from(KakaoErrorCode.OIDC_AUTH_FAILED);
		}
	}
}
