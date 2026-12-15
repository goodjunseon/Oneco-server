package com.oneco.backend.mission.application.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.family.domain.relation.FamilyRelationId;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.port.in.MissionReadUseCase;
import com.oneco.backend.mission.application.port.out.MemberNicknamePort;
import com.oneco.backend.mission.application.port.out.CategoryLookupPort;
import com.oneco.backend.mission.application.port.out.FamilyRelationLookupPort;
import com.oneco.backend.mission.application.port.out.MissionReadPort;
import com.oneco.backend.mission.domain.mission.Mission;
import com.oneco.backend.mission.domain.mission.MissionPhase;
import com.oneco.backend.mission.domain.exception.MissionErrorCode;
import com.oneco.backend.mission.application.dto.MissionCountResult;
import com.oneco.backend.mission.application.dto.MissionPageResult;
import com.oneco.backend.mission.application.dto.MissionDetailResult;
import com.oneco.backend.mission.application.dto.MissionSummaryResult;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true) // 읽기 전용 트랜잭션 설정
public class MissionReadService implements MissionReadUseCase {

	private final MissionReadPort missionPort;
	private final FamilyRelationLookupPort familyRelationPort;
	private final CategoryLookupPort categoryLookupPort;
	private final MemberNicknamePort memberNicknamePort;

	@Override
	public MissionPageResult getInProgressMissions(MemberId memberId, Long lastId, Integer size) {
		return getMissions(memberId, lastId, size, MissionPhase.IN_PROGRESS);
	}

	@Override
	public MissionPageResult getFinishedMissions(MemberId memberId, Long lastId, Integer size) {
		return getMissions(memberId, lastId, size, MissionPhase.FINISHED);
	}

	private MissionPageResult getMissions(MemberId memberId, Long lastId, Integer size, MissionPhase phase) {
		FamilyRelationId relationId = familyRelationPort.findRelationIdByMemberId(memberId);
		long cursor = lastId == null ? Long.MAX_VALUE : lastId;
		int pageSize = size == null || size <= 0 ? 5 : size;
		List<Mission> missions = missionPort.findByFamilyRelationAndPhase(relationId, phase, cursor, pageSize);
		return toCursorResponse(missions, pageSize);
	}

	private MissionPageResult toCursorResponse(List<Mission> missions, int pageSize) {
		// Mission을 MissionSummaryResult로 변환
		List<MissionSummaryResult> content = missions.stream()
			.map(this::toMissionSummaryResult)
			.collect(Collectors.toList());
		// 다음 커서 설정: 마지막 미션의 ID, 없으면 null
		Long nextCursor = missions.isEmpty() ? null : missions.get(missions.size() - 1).getId();
		boolean hasNext = missions.size() == pageSize;
		return new MissionPageResult(content, nextCursor, hasNext);
	}

	private MissionSummaryResult toMissionSummaryResult(Mission mission) {
		String missionTitle = categoryLookupPort.getCategoryTitle(mission.getCategoryId()).getValue();

		// rewardTitle이 null일 수 있으므로 조건부로 처리
		String rewardTitle = mission.getReward() == null ? null : mission.getReward().getTitle();
		return new MissionSummaryResult(
			mission.getId(),
			missionTitle,
			rewardTitle,
			mission.getStatus().name() // Enum의 name() 메서드를 사용하여 문자열로 변환
		);
	}

	@Override
	public MissionCountResult countMyMissions(MemberId memberId) {
		// memberId로 가족 관계 조회
		FamilyRelationId relationId = familyRelationPort.findRelationIdByMemberId(memberId);

		// 전체 미션 개수, 진행중인 미션 개수, 종료된 미션 개수 조회
		long totalCount = missionPort.countMissionsByFamilyRelation(relationId);

		long inProgressCount = missionPort.countMissionsByFamilyRelationAndPhase(relationId, MissionPhase.IN_PROGRESS);
		long finishedCount = missionPort.countMissionsByFamilyRelationAndPhase(relationId, MissionPhase.FINISHED);

		return new MissionCountResult(totalCount, inProgressCount, finishedCount);
	}

	// 회원의 진행중인 미션이 있는지 확인하는 메서드
	@Override
	public boolean existsInProgressMission(MemberId memberId) {
		// memberId로 가족 관계 조회
		FamilyRelationId relationId = familyRelationPort.findRelationIdByMemberId(memberId);

		return missionPort.existsByFamilyRelationAndPhase(relationId, MissionPhase.IN_PROGRESS);
	}

	@Override
	public MissionDetailResult getMissionDetailById(MemberId memberId, Long missionId) {
		Mission mission = missionPort.findById(missionId);
		FamilyRelationId relationId = familyRelationPort.findRelationIdByMemberId(memberId);

		if (!mission.getFamilyRelationId().equals(relationId)) {
			throw BaseException.from(MissionErrorCode.INVALID_FAMILY_RELATION_MEMBERS);
		}

		String categoryTitle = categoryLookupPort.getCategoryTitle(mission.getCategoryId()).getValue();
		String rewardTitle = mission.getReward() == null ? null : mission.getReward().getTitle();
		String rewardMessage = mission.getReward() == null ? null : mission.getReward().getMessage();
		// 수신자, 요청자 닉네임 조회
		String recipient = memberNicknamePort.getNickname(mission.getRecipientId());
		String requester = memberNicknamePort.getNickname(mission.getRequesterId());
		return new MissionDetailResult(
			mission.getId(),
			categoryTitle,
			rewardTitle,
			rewardMessage,
			mission.getPeriod().getStartDate(),
			mission.getPeriod().getEndDate(),
			mission.getStatus().name(),
			memberId.getValue(),
			mission.getRecipientId().getValue(),
			mission.getRequesterId().getValue(),
			recipient,
			requester
		);
	}
}
