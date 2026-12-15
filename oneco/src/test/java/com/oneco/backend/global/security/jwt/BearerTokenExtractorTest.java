package com.oneco.backend.global.security.jwt;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.oneco.backend.global.exception.JwtAuthenticationException;
import com.oneco.backend.global.exception.constant.JwtErrorCode;

class BearerTokenExtractorTest {

	@Test
	void extractOrNull_returnsTokenWhenPrefixPresent() {
		String token = BearerTokenExtractor.extractOrNull("Bearer abc.def.ghi");

		assertEquals("abc.def.ghi", token);
	}

	@Test
	void extractOrNull_returnsNullWhenHeaderInvalid() {
		assertNull(BearerTokenExtractor.extractOrNull(null));
		assertNull(BearerTokenExtractor.extractOrNull(""));
		assertNull(BearerTokenExtractor.extractOrNull("Basic abc"));
		assertNull(BearerTokenExtractor.extractOrNull("Bearer    "));
	}

	@Test
	void extractOrThrow_throwsWhenHeaderMissing() {
		for (String header : new String[] {"Basic abc", null}) {
			JwtAuthenticationException error = assertThrows(JwtAuthenticationException.class,
				() -> BearerTokenExtractor.extractOrThrow(header));
			assertEquals(JwtErrorCode.TOKEN_NOT_FOUND, error.getErrorCode());
		}
	}
}
