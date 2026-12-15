package com.oneco.backend.mission;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.family.domain.relation.FamilyRelationId;
import com.oneco.backend.global.config.JpaConfig;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.domain.mission.*;
import com.oneco.backend.mission.infrastructure.MissionPersistenceAdapter;

@DataJpaTest
@ActiveProfiles("test")
@Import({JpaConfig.class, MissionPersistenceAdapter.class})
class MissionPersistenceContractTest {
	@Autowired MissionPersistenceAdapter adapter;
	@Test
	void listingCountsExistenceAndCursorsUseTheSameStatusGroups() {
		var family = FamilyRelationId.of(3L);
		for (MissionStatus status : MissionStatus.values()) {
			Mission m = Mission.of(MemberId.of(1L), MemberId.of(2L), family, CategoryId.of(4L),
				MissionPeriod.of(LocalDate.now(), LocalDate.now().plusDays(1)), null);
			ReflectionTestUtils.setField(m, "status", status);
			adapter.save(m);
		}
		List<MissionStatus> inProgress = Arrays.stream(MissionStatus.values()).filter(MissionStatus::isInProgress).toList();
		List<MissionStatus> finished = Arrays.stream(MissionStatus.values()).filter(MissionStatus::isFinished).toList();
		List<Mission> active = adapter.findByFamilyRelationAndPhase(family, MissionPhase.IN_PROGRESS, Long.MAX_VALUE, 20);
		List<Mission> done = adapter.findByFamilyRelationAndPhase(family, MissionPhase.FINISHED, Long.MAX_VALUE, 20);
		assertEquals(inProgress.size(), active.size());
		assertEquals(finished.size(), done.size());
		assertEquals(Set.of(MissionStatus.APPROVAL_REQUEST, MissionStatus.APPROVAL_ACCEPTED, MissionStatus.IN_PROGRESS),
			active.stream().map(Mission::getStatus).collect(Collectors.toSet()));
		assertEquals(Set.of(MissionStatus.APPROVAL_REJECTED, MissionStatus.COMPLETED, MissionStatus.FAILED,
			MissionStatus.REWARD_REQUESTED, MissionStatus.REWARD_COMPLETED),
			done.stream().map(Mission::getStatus).collect(Collectors.toSet()));
		assertEquals(active.size(), adapter.countMissionsByFamilyRelationAndPhase(family, MissionPhase.IN_PROGRESS));
		assertEquals(done.size(), adapter.countMissionsByFamilyRelationAndPhase(family, MissionPhase.FINISHED));
		assertTrue(adapter.existsByFamilyRelationAndPhase(family, MissionPhase.IN_PROGRESS));
		assertFalse(adapter.existsByFamilyRelationAndPhase(FamilyRelationId.of(99L), MissionPhase.IN_PROGRESS));
		assertTrue(adapter.findByFamilyRelationAndPhase(FamilyRelationId.of(99L), MissionPhase.IN_PROGRESS,
			Long.MAX_VALUE, 20).isEmpty());
		assertEquals(MissionStatus.values().length, adapter.countMissionsByFamilyRelation(family));
		for (int i = 1; i < active.size(); i++) {
			assertTrue(active.get(i - 1).getId() > active.get(i).getId());
		}
		for (int i = 1; i < done.size(); i++) {
			assertTrue(done.get(i - 1).getId() > done.get(i).getId());
		}
		assertEquals(active.get(1).getId(), adapter.findByFamilyRelationAndPhase(family, MissionPhase.IN_PROGRESS, active.get(0).getId(), 1).get(0).getId());
		List<Mission> starting = adapter.findAllMissionsStartingToday(LocalDate.now());
		assertEquals(1, starting.size());
		assertEquals(MissionStatus.APPROVAL_ACCEPTED, starting.get(0).getStatus());
	}
}
