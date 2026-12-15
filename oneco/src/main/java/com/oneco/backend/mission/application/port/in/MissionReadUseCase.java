package com.oneco.backend.mission.application.port.in;

import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.dto.MissionCountResult;
import com.oneco.backend.mission.application.dto.MissionDetailResult;
import com.oneco.backend.mission.application.dto.MissionPageResult;

public interface MissionReadUseCase {
	MissionPageResult getInProgressMissions(MemberId memberId, Long lastId, Integer size);
	MissionPageResult getFinishedMissions(MemberId memberId, Long lastId, Integer size);
	MissionCountResult countMyMissions(MemberId memberId);
	boolean existsInProgressMission(MemberId memberId);
	MissionDetailResult getMissionDetailById(MemberId memberId, Long missionId);
}
