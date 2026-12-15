package com.oneco.backend.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStringCommands;
import org.springframework.data.redis.connection.RedisStringCommands.SetOption;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.types.Expiration;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;
import com.oneco.backend.auth.application.port.out.LoginBridgeStore;
import com.oneco.backend.auth.infrastructure.bridge.RedisLoginBridgeStore;
import com.oneco.backend.global.config.RedisConfig;

class RedisLoginBridgeStoreTest {

	private final RedisStringCommands strings = mock(RedisStringCommands.class);
	private final Map<String, RedisEntry> entries = new HashMap<>();
	private long seconds;
	private LoginBridgeStore store;

	@BeforeEach
	void setUp() {
		RedisConnection connection = mock(RedisConnection.class, CALLS_REAL_METHODS);
		RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
		when(factory.getConnection()).thenReturn(connection);
		when(connection.stringCommands()).thenReturn(strings);
		RedisTemplate<String, Object> template = new RedisConfig().redisTemplate(factory);
		template.afterPropertiesSet();
		store = new RedisLoginBridgeStore(template);

		when(strings.set(any(byte[].class), any(byte[].class), any(Expiration.class), eq(SetOption.UPSERT)))
			.thenAnswer(invocation -> {
				Expiration ttl = invocation.getArgument(2);
				entries.put(string(invocation.getArgument(0)),
					new RedisEntry(invocation.getArgument(1), seconds + ttl.getExpirationTimeInSeconds()));
				return true;
			});
		when(strings.getDel(any(byte[].class))).thenAnswer(invocation -> {
			RedisEntry entry = entries.remove(string(invocation.getArgument(0)));
			return entry == null || seconds >= entry.expiresAt() ? null : entry.value();
		});
	}

	@Test
	void firstConsumeReturnsResultAndSecondConsumeReturnsNull() {
		KakaoLoginResponse result = KakaoLoginResponse.existing("access", "refresh");
		String key = store.save(result);
		seconds = 59;

		assertEquals(result, store.consume(key));
		assertNull(store.consume(key));
	}

	@Test
	void unconsumedResultExpiresAfterSixtySeconds() {
		String key = store.save(KakaoLoginResponse.onboarding("onboarding"));
		seconds = 60;

		assertNull(store.consume(key));
	}

	@Test
	void consumesExistingRedisJsonWithTheOriginalTypeName() {
		entries.put("login-bridge:legacy-key", new RedisEntry(bytes("""
			{"@class":"com.oneco.backend.auth.application.dto.KakaoLoginResponse","isNew":true,
			"accessToken":null,"refreshToken":null,"onboardingToken":"legacy-onboarding"}
			"""), 60));

		assertEquals(KakaoLoginResponse.onboarding("legacy-onboarding"), store.consume("legacy-key"));
		verify(strings).getDel(aryEq(bytes("login-bridge:legacy-key")));
	}

	private static String string(byte[] value) {
		return new String(value, StandardCharsets.UTF_8);
	}

	private static byte[] bytes(String value) {
		return value.getBytes(StandardCharsets.UTF_8);
	}

	private record RedisEntry(byte[] value, long expiresAt) {
	}
}
