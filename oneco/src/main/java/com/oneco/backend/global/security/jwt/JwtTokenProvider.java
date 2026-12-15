package com.oneco.backend.global.security.jwt;

import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

import com.oneco.backend.global.security.jwt.config.JwtProperties;
import com.oneco.backend.global.security.jwt.config.JwtPurpose;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.MacAlgorithm;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Component
public class JwtTokenProvider {

	private static final String CLAIM_ROLE = "role";
	private static final String CLAIM_PURPOSE = "purpose";

	private final JwtProperties jwtProperties;
	private final JwtKeyProvider jwtKeyProvider;

	public String createAccessToken(Long memberId, String role) {
		return createToken(JwtPurpose.ACCESS, String.valueOf(memberId), role);
	}

	public String createRefreshToken(Long memberId) {
		return createToken(JwtPurpose.REFRESH, String.valueOf(memberId), null);
	}

	public String createOnboardingToken(String subject) {
		return createToken(JwtPurpose.ONBOARDING, subject, null);
	}

	private String createToken(JwtPurpose purpose, String subject, String role) {
		long now = System.currentTimeMillis();
		JwtProperties.PurposeProps props = jwtProperties.get(purpose);
		// *1000 해서 ms 바꿔서 만료 시간 expiry 생성
		long validitySeconds = props.getValidityInSeconds();
		Date expiry = new Date(now + validitySeconds * 1000L);

		SecretKey key = jwtKeyProvider.getKey(purpose);
		MacAlgorithm alg = props.getAlgorithm().toJjwt();

		JwtBuilder builder = Jwts.builder()
			.subject(subject)
			.claim(CLAIM_PURPOSE, purpose.name())
			.issuedAt(new Date(now))
			.expiration(expiry);

		// Access 토큰 등 인가가 필요한 경우에만 role 클레임 포함
		if (role != null && !role.isBlank()) {
			builder.claim(CLAIM_ROLE, role);
		}

		return builder.signWith(key, alg).compact();
	}
}
