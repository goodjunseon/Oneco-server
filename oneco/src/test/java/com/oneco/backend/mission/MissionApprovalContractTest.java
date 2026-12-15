package com.oneco.backend.mission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.family.domain.relation.FamilyRelationId;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.dto.ApproveMissionCommand;
import com.oneco.backend.mission.application.port.out.MissionPersistencePort;
import com.oneco.backend.mission.application.service.MissionApprovalService;
import com.oneco.backend.mission.domain.exception.MissionErrorCode;
import com.oneco.backend.mission.domain.mission.*;

class MissionApprovalContractTest {
	private final MissionPersistencePort port = mock(MissionPersistencePort.class);
	private final MissionApprovalService service = new MissionApprovalService(port);
	private Mission mission(LocalDate start, LocalDate end) {
		Mission mission = Mission.of(MemberId.of(1L), MemberId.of(2L), FamilyRelationId.of(3L),
			CategoryId.of(4L), MissionPeriod.of(start, end), null);
		when(port.findById(7L)).thenReturn(mission);
		return mission;
	}
	@Test
	void acceptsBeforeStartAndOnStartAndOnEnd() {
		LocalDate today = LocalDate.now();
		Mission before = mission(today.plusDays(1), today.plusDays(2));
		assertEquals(MissionStatus.APPROVAL_ACCEPTED, service.decide(new ApproveMissionCommand(7L, 2L, true)).status());
		Mission start = mission(today, today.plusDays(1));
		assertEquals(MissionStatus.IN_PROGRESS, service.decide(new ApproveMissionCommand(7L, 2L, true)).status());
		Mission end = mission(today.minusDays(1), today);
		assertEquals(MissionStatus.IN_PROGRESS, service.decide(new ApproveMissionCommand(7L, 2L, true)).status());
		verify(port).save(before);
		verify(port).save(start);
		verify(port).save(end);
	}
	@Test
	void rejectsBeforeStart() {
		LocalDate today = LocalDate.now();
		mission(today.plusDays(1), today.plusDays(2));
		assertEquals(MissionStatus.APPROVAL_REJECTED, service.decide(new ApproveMissionCommand(7L, 2L, false)).status());
	}

	@Test
	void rejectsOnEndDateButNotAfterIt() {
		LocalDate today = LocalDate.now();
		mission(today.minusDays(1), today);
		assertEquals(MissionStatus.APPROVAL_REJECTED, service.decide(new ApproveMissionCommand(7L, 2L, false)).status());
		mission(today.minusDays(2), today.minusDays(1));
		BaseException error = assertThrows(BaseException.class,
			() -> service.decide(new ApproveMissionCommand(7L, 2L, false)));
		assertEquals(MissionErrorCode.LATE_MISSION_APPROVAL.getCode(), error.getCode());
	}
	@Test
	void validatesRecipientThenStatusThenExpiry() {
		LocalDate today = LocalDate.now();
		Mission expired = mission(today.minusDays(3), today.minusDays(1));
		expired.decideApproval(MemberId.of(2L), false, today.minusDays(2));
		assertError(MissionErrorCode.MISSION_APPROVAL_FORBIDDEN, 3L);
		assertError(MissionErrorCode.INVALID_UPDATE_MISSION_STATUS, 2L);
		mission(today.minusDays(3), today.minusDays(1));
		assertError(MissionErrorCode.LATE_MISSION_APPROVAL, 2L);
		verify(port, never()).save(any());
	}
	private void assertError(MissionErrorCode expected, long recipient) {
		BaseException ex = assertThrows(BaseException.class, () -> service.decide(new ApproveMissionCommand(7L, recipient, true)));
		assertEquals(expected.getCode(), ex.getCode());
		assertEquals(expected.getHttpStatus(), ex.getHttpStatus());
	}
}
