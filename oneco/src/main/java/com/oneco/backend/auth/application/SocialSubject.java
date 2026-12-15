package com.oneco.backend.auth.application;

import com.oneco.backend.auth.domain.oauth.SocialProvider;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.JwtErrorCode;

public record SocialSubject(SocialProvider provider, String socialAccountId) {

	public static SocialSubject parse(String subject) {
		if (subject == null || subject.isBlank()) {
			throw BaseException.from(JwtErrorCode.INVALID_TOKEN);
		}

		String[] parts = subject.split(":", 2);
		if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
			throw BaseException.from(JwtErrorCode.INVALID_TOKEN);
		}

		try {
			return new SocialSubject(SocialProvider.valueOf(parts[0]), parts[1]);
		} catch (IllegalArgumentException exception) {
			throw BaseException.from(JwtErrorCode.INVALID_TOKEN);
		}
	}

	public String encoded() {
		return provider.name() + ":" + socialAccountId;
	}
}
