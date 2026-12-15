package com.oneco.backend.family.infrastructure.persistence;

import java.time.Duration;
import java.util.Optional;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import com.oneco.backend.family.application.port.out.InvitationCodeStorePort;
import com.oneco.backend.family.domain.invitation.dto.FamilyInvitationRedisInfo;
import com.oneco.backend.member.domain.MemberId;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class InvitationCodeRedisAdapter implements InvitationCodeStorePort {

	private static final String CODE_KEY_PREFIX = "family:invitation:code:";
	private static final String INVITER_KEY_PREFIX = "family:invitation:inviter:";

	private final RedisTemplate<String, Object> redisTemplate;

	@Override
	public void save(String code, MemberId inviterId, Duration ttl) {
		String codeKey = CODE_KEY_PREFIX + code;
		String inviterKey = INVITER_KEY_PREFIX + inviterId.getValue();
		redisTemplate.opsForValue().set(codeKey, new FamilyInvitationRedisInfo(inviterId.getValue()), ttl);
		redisTemplate.opsForValue().set(inviterKey, code, ttl);
	}

	@Override
	public Optional<MemberId> findInviterId(String code) {
		String key = CODE_KEY_PREFIX + code;
		FamilyInvitationRedisInfo info = (FamilyInvitationRedisInfo)redisTemplate.opsForValue().get(key);
		return Optional.ofNullable(info).map(value -> MemberId.of(value.inviterId()));
	}

	@Override
	public Optional<String> findCodeByInviterId(MemberId inviterId) {
		String key = INVITER_KEY_PREFIX + inviterId.getValue();
		String code = (String)redisTemplate.opsForValue().get(key);
		return Optional.ofNullable(code);
	}

	@Override
	public Optional<Long> getRemainingSeconds(String code) {
		String key = CODE_KEY_PREFIX + code;
		Long seconds = redisTemplate.getExpire(key);
		if (seconds == null || seconds < 0) {
			return Optional.empty();
		}
		return Optional.of(seconds);
	}
}
