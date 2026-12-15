package com.oneco.backend.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.oneco.backend.auth.application.SocialSubject;
import com.oneco.backend.auth.domain.oauth.SocialProvider;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.JwtErrorCode;

class SocialSubjectTest {

	@Test
	void parse_keepsProviderAndEntireSocialId() {
		SocialSubject subject = SocialSubject.parse("KAKAO:account:123");

		assertEquals(SocialProvider.KAKAO, subject.provider());
		assertEquals("account:123", subject.socialAccountId());
		assertEquals("KAKAO:account:123", subject.encoded());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"NOCOLON", ":123", "UNKNOWN:abc", "KAKAO:", "KAKAO: "})
	void parse_whenFormatInvalid_throwsInvalidToken(String value) {
		BaseException ex = assertThrows(BaseException.class, () -> SocialSubject.parse(value));

		assertEquals(JwtErrorCode.INVALID_TOKEN.getCode(), ex.getCode());
	}
}
