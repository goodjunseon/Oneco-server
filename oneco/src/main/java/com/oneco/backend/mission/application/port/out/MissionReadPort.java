package com.oneco.backend.mission.application.port.out;

import java.util.List;

import com.oneco.backend.family.domain.relation.FamilyRelationId;
import com.oneco.backend.mission.domain.mission.Mission;
import com.oneco.backend.mission.domain.mission.MissionPhase;

public interface MissionReadPort {
	Mission findById(Long missionId);

	List<Mission> findByFamilyRelationAndPhase(FamilyRelationId relationId, MissionPhase phase, Long lastId, int size);

	long countMissionsByFamilyRelation(FamilyRelationId relationId);

	long countMissionsByFamilyRelationAndPhase(FamilyRelationId relationId, MissionPhase phase);

	boolean existsByFamilyRelationAndPhase(FamilyRelationId relationId, MissionPhase phase);
}
