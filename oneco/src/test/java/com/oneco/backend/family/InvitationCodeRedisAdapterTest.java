package com.oneco.backend.family;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisKeyCommands;
import org.springframework.data.redis.connection.RedisStringCommands;
import org.springframework.data.redis.connection.RedisStringCommands.SetOption;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.types.Expiration;

import com.oneco.backend.family.application.port.out.InvitationCodeStorePort;
import com.oneco.backend.family.infrastructure.persistence.InvitationCodeRedisAdapter;
import com.oneco.backend.global.config.RedisConfig;
import com.oneco.backend.member.domain.MemberId;

class InvitationCodeRedisAdapterTest {

	private static final String CODE = "ONECO123";
	private static final MemberId INVITER = MemberId.of(42L);
	private static final byte[] CODE_KEY = bytes("family:invitation:code:" + CODE);
	private static final byte[] INVITER_KEY = bytes("family:invitation:inviter:42");
	private static final byte[] CODE_JSON = bytes("\"" + CODE + "\"");
	private static final byte[] LEGACY_INVITATION = bytes("""
		{"@class":"com.oneco.backend.family.domain.invitation.dto.FamilyInvitationRedisInfo","inviterId":42}
		""".strip());

	private final RedisStringCommands strings = mock(RedisStringCommands.class);
	private final RedisKeyCommands keys = mock(RedisKeyCommands.class);
	private InvitationCodeStorePort store;

	@BeforeEach
	void setUp() {
		RedisConnection connection = mock(RedisConnection.class, CALLS_REAL_METHODS);
		RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
		when(factory.getConnection()).thenReturn(connection);
		when(connection.stringCommands()).thenReturn(strings);
		when(connection.keyCommands()).thenReturn(keys);
		RedisTemplate<String, Object> template = new RedisConfig().redisTemplate(factory);
		template.afterPropertiesSet();
		store = new InvitationCodeRedisAdapter(template);
	}

	@Test
	void readsExistingInvitationKeysAndLegacyJson() {
		when(strings.get(CODE_KEY)).thenReturn(LEGACY_INVITATION);
		when(strings.get(INVITER_KEY)).thenReturn(CODE_JSON);
		when(keys.ttl(CODE_KEY)).thenReturn(123L);

		assertEquals(Optional.of(INVITER), store.findInviterId(CODE));
		assertEquals(Optional.of(CODE), store.findCodeByInviterId(INVITER));
		assertEquals(Optional.of(123L), store.getRemainingSeconds(CODE));
	}

	@Test
	void writesCompatibleJsonToBothKeysWithTheSameTtl() {
		store.save(CODE, INVITER, Duration.ofDays(1));

		ArgumentCaptor<Expiration> ttl = ArgumentCaptor.forClass(Expiration.class);
		verify(strings).set(aryEq(CODE_KEY), aryEq(LEGACY_INVITATION), ttl.capture(), eq(SetOption.UPSERT));
		verify(strings).set(aryEq(INVITER_KEY), aryEq(CODE_JSON), ttl.capture(), eq(SetOption.UPSERT));
		assertEquals(86_400, ttl.getAllValues().get(0).getExpirationTimeInSeconds());
		assertEquals(86_400, ttl.getAllValues().get(1).getExpirationTimeInSeconds());
	}

	@Test
	void reportsMissingValuesAndExpiredTtlAsEmpty() {
		when(keys.ttl(CODE_KEY)).thenReturn(-2L);

		assertTrue(store.findInviterId(CODE).isEmpty());
		assertTrue(store.findCodeByInviterId(INVITER).isEmpty());
		assertTrue(store.getRemainingSeconds(CODE).isEmpty());
	}

	private static byte[] bytes(String value) {
		return value.getBytes(StandardCharsets.UTF_8);
	}
}
