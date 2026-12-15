package com.oneco.backend.mission.infrastructure;

import org.springframework.stereotype.Component;

import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.member.infrastructure.persistence.MemberJpaRepository;
import com.oneco.backend.mission.application.port.out.MemberNicknamePort;
import com.oneco.backend.mission.domain.exception.MissionErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class MemberNicknameAdapter implements MemberNicknamePort {
	private final MemberJpaRepository repository;

	@Override
	public String getNickname(MemberId memberId) {
		return repository.findById(memberId.getValue())
			.orElseThrow(() -> BaseException.from(MissionErrorCode.MEMBER_NOT_FOUND)).getNickname();
	}
}
