package com.oneco.backend.global.security.jwt;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.JwtErrorCode;
import com.oneco.backend.global.security.jwt.config.JwtProperties;
import com.oneco.backend.global.security.jwt.config.JwtPurpose;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

class JwtTokenProviderTest {

	private final JwtAuthenticationFactory authenticationFactory = new JwtAuthenticationFactory();

	@Test
	void createAccessToken_embedsFamilyRoleAndNormalizesGrantedAuthority() {
		Fixture fixture = createFixture();

		String token = fixture.provider().createAccessToken(10L, "PARENT");

		// JWT를 바로 파싱하여 클레임을 검증
		Claims claims = Jwts.parser()
			.verifyWith(fixture.keyProvider().getKey(JwtPurpose.ACCESS))
			.build()
			.parseSignedClaims(token)
			.getPayload();

		assertEquals("10", claims.getSubject());
		assertEquals(JwtPurpose.ACCESS.name(), claims.get("purpose"));
		assertEquals("PARENT", claims.get("role"));
		var auth = authenticationFactory.fromClaims(claims);
		assertEquals("PARENT", ((JwtPrincipal) auth.getPrincipal()).familyRole());
		assertTrue(auth.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_PARENT")));
	}

	@Test
	void getAuthentication_buildsPrincipalAndAuthoritiesFromClaims() {
		Fixture fixture = createFixture();
		String token = fixture.provider().createAccessToken(99L, "ROLE_ADMIN");
		Claims claims = Jwts.parser()
			.verifyWith(fixture.keyProvider().getKey(JwtPurpose.ACCESS))
			.build()
			.parseSignedClaims(token)
			.getPayload();

		Authentication authentication = authenticationFactory.fromClaims(claims);

		assertTrue(authentication instanceof UsernamePasswordAuthenticationToken);
		JwtPrincipal principal = (JwtPrincipal) authentication.getPrincipal();
		assertEquals(99L, principal.memberId());
		assertEquals("ACCESS", principal.purpose());
		assertTrue(authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN")));
	}

	@Test
	void getAuthentication_whenSubjectMissing_throwsInvalidToken() {
		Claims claims = Jwts.claims().add("purpose", JwtPurpose.ACCESS.name()).build();

		BaseException ex = assertThrows(BaseException.class, () -> authenticationFactory.fromClaims(claims));
		assertEquals(JwtErrorCode.INVALID_TOKEN.getCode(), ex.getCode());
	}

	@Test
	void getAuthentication_whenPurposeNotAccess_throwsPurposeMismatch() {
		Claims claims = Jwts.claims().subject("1").add("purpose", JwtPurpose.REFRESH.name()).build();

		BaseException ex = assertThrows(BaseException.class, () -> authenticationFactory.fromClaims(claims));
		assertEquals(JwtErrorCode.TOKEN_PURPOSE_MISMATCH.getCode(), ex.getCode());
	}

	@Test
	void createOnboardingToken_preservesSubjectPurposeAndExpiry() {
		Fixture fixture = createFixture();
		String token = fixture.provider().createOnboardingToken("KAKAO:12345");

		Claims claims = Jwts.parser()
			.verifyWith(fixture.keyProvider().getKey(JwtPurpose.ONBOARDING))
			.build()
			.parseSignedClaims(token)
			.getPayload();

		assertEquals("KAKAO:12345", claims.getSubject());
		assertEquals(JwtPurpose.ONBOARDING.name(), claims.get("purpose"));
		assertEquals(Duration.ofMinutes(5),
			Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()));
		assertNull(claims.get("role"));
	}

	private Fixture createFixture() {
		JwtProperties properties = new JwtProperties();
		String baseSecret = Base64.getEncoder()
			.encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

		properties.getAccess().setSecretKey(baseSecret);
		properties.getAccess().setValidityInSeconds(3600);

		properties.getRefresh().setSecretKey(baseSecret);
		properties.getRefresh().setValidityInSeconds(3600);

		properties.getOnboarding().setSecretKey(baseSecret);
		properties.getOnboarding().setValidityInSeconds(300);

		JwtKeyProvider keyProvider = new JwtKeyProvider(properties);
		keyProvider.init(); // @PostConstruct 대체 호출

		JwtTokenProvider provider = new JwtTokenProvider(properties, keyProvider);
		return new Fixture(keyProvider, provider);
	}

	private record Fixture(JwtKeyProvider keyProvider, JwtTokenProvider provider) {
	}
}
