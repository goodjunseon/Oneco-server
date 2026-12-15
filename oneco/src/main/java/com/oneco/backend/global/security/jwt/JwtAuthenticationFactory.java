package com.oneco.backend.global.security.jwt;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.JwtErrorCode;
import com.oneco.backend.global.security.jwt.config.JwtPurpose;

import io.jsonwebtoken.Claims;

@Component
public class JwtAuthenticationFactory {

	public Authentication fromClaims(Claims claims) {
		Objects.requireNonNull(claims, "claims must not be null");
		String subject = claims.getSubject();
		if (subject == null || subject.isBlank()) {
			throw BaseException.from(JwtErrorCode.INVALID_TOKEN);
		}
		String purpose = claims.get("purpose", String.class);
		if (!JwtPurpose.ACCESS.name().equals(purpose)) {
			throw BaseException.from(JwtErrorCode.TOKEN_PURPOSE_MISMATCH);
		}

		Long memberId;
		try {
			memberId = Long.parseLong(subject);
		} catch (NumberFormatException exception) {
			throw BaseException.from(JwtErrorCode.INVALID_TOKEN);
		}

		String role = normalizeRole(claims.get("role", String.class));
		JwtPrincipal principal = new JwtPrincipal(memberId, subject, purpose, role);
		return new UsernamePasswordAuthenticationToken(principal, null,
			List.of(new SimpleGrantedAuthority("ROLE_" + role)));
	}

	private String normalizeRole(String role) {
		if (role == null || role.isBlank()) {
			return null;
		}
		String name = role.trim();
		if (name.startsWith("ROLE_")) {
			name = name.substring("ROLE_".length());
		}
		return name.trim().toUpperCase(Locale.ROOT);
	}
}
