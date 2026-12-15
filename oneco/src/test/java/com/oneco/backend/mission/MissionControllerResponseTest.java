package com.oneco.backend.mission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.oneco.backend.global.security.jwt.JwtPrincipal;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.dto.MissionCountResult;
import com.oneco.backend.mission.application.dto.MissionDetailResult;
import com.oneco.backend.mission.application.dto.MissionPageResult;
import com.oneco.backend.mission.application.dto.MissionSummaryResult;
import com.oneco.backend.mission.application.port.in.ApproveMissionUseCase;
import com.oneco.backend.mission.application.port.in.CreateMissionUseCase;
import com.oneco.backend.mission.application.port.in.MissionReadUseCase;
import com.oneco.backend.mission.presentation.MissionController;
import com.oneco.backend.mission.presentation.request.MissionCursorRequest;

class MissionControllerResponseTest {
	private final MissionReadUseCase reads = mock(MissionReadUseCase.class);
	private final MissionController controller = new MissionController(mock(CreateMissionUseCase.class),
		mock(ApproveMissionUseCase.class), reads);
	private final JwtPrincipal principal = new JwtPrincipal(1L, "subject", "ACCESS", "PARENT");
	private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

	@Test
	void mapsPageAndDetailWithoutChangingJsonFields() throws Exception {
		when(reads.getInProgressMissions(MemberId.of(1L), null, 5)).thenReturn(new MissionPageResult(
			List.of(new MissionSummaryResult(9L, "category", null, "IN_PROGRESS")), 9L, true));
		var page = json.valueToTree(controller.getInProgressMissions(principal, new MissionCursorRequest(null, null))
			.getBody()).path("data");
		assertEquals(9, page.path("nextCursor").asLong());
		assertTrue(page.path("hasNext").asBoolean());
		assertEquals("category", page.path("content").get(0).path("categoryTitle").asText());
		assertTrue(page.path("content").get(0).path("rewardTitle").isNull());

		when(reads.getMissionDetailById(MemberId.of(1L), 9L)).thenReturn(new MissionDetailResult(9L, "category",
			"gift", "message", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3), "IN_PROGRESS", 1L, 2L,
			1L, "child", "parent"));
		var detail = json.valueToTree(controller.getMissionById(9L, principal).getBody()).path("data");
		assertEquals("gift", detail.path("rewardTitle").asText());
		assertEquals("message", detail.path("rewardMessage").asText());
		assertEquals("child", detail.path("recipientNickname").asText());
		assertEquals("parent", detail.path("requesterNickname").asText());
		assertEquals("IN_PROGRESS", detail.path("missionStatus").asText());
	}

	@Test
	void mapsCountsAndExistence() {
		when(reads.countMyMissions(MemberId.of(1L))).thenReturn(new MissionCountResult(4, 3, 1));
		when(reads.existsInProgressMission(MemberId.of(1L))).thenReturn(true);
		var count = controller.getMyMissionCount(principal).getBody().getData();
		assertEquals(4, count.totalMissionCount());
		assertEquals(3, count.inProgressMissionCount());
		assertEquals(1, count.finishedMissionCount());
		assertTrue(controller.existsInProgressMission(principal).getBody().getData().hasMission());
	}
}
