package com.oneco.backend.mission.application.service;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.dto.ApproveMissionCommand;
import com.oneco.backend.mission.application.dto.MissionResult;
import com.oneco.backend.mission.application.port.in.ApproveMissionUseCase;
import com.oneco.backend.mission.application.port.out.MissionPersistencePort;
import com.oneco.backend.mission.domain.mission.Mission;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MissionApprovalService implements ApproveMissionUseCase {

	private final MissionPersistencePort missionPort;

	@Override
	@Transactional
	public MissionResult decide(ApproveMissionCommand command) {
		// 미션 조회
		Mission mission = missionPort.findById(command.missionId());

		mission.decideApproval(MemberId.of(command.recipientId()), command.accepted(), LocalDate.now());

		missionPort.save(mission);
		return new MissionResult(mission.getId(), mission.getStatus());
	}
}
