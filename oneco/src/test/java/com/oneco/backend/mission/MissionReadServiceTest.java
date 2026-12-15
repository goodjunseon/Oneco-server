package com.oneco.backend.mission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.category.domain.category.CategoryTitle;
import com.oneco.backend.family.domain.relation.FamilyRelationId;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.application.port.out.CategoryLookupPort;
import com.oneco.backend.mission.application.port.out.FamilyRelationLookupPort;
import com.oneco.backend.mission.application.port.out.MemberNicknamePort;
import com.oneco.backend.mission.application.port.out.MissionReadPort;
import com.oneco.backend.mission.application.service.MissionReadService;
import com.oneco.backend.mission.domain.exception.MissionErrorCode;
import com.oneco.backend.mission.domain.mission.Mission;
import com.oneco.backend.mission.domain.mission.MissionPeriod;
import com.oneco.backend.mission.domain.mission.MissionPhase;

class MissionReadServiceTest {
	private final MissionReadPort missions = mock(MissionReadPort.class);
	private final FamilyRelationLookupPort families = mock(FamilyRelationLookupPort.class);
	private final CategoryLookupPort categories = mock(CategoryLookupPort.class);
	private final MemberNicknamePort members = mock(MemberNicknamePort.class);
	private final MissionReadService service = new MissionReadService(missions, families, categories, members);
	private final MemberId requester = MemberId.of(1L);
	private final MemberId recipient = MemberId.of(2L);
	private final FamilyRelationId family = FamilyRelationId.of(3L);

	private Mission mission(long id) {
		Mission mission = Mission.of(requester, recipient, family, CategoryId.of(4L),
			MissionPeriod.of(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3)), null);
		ReflectionTestUtils.setField(mission, "id", id);
		return mission;
	}

	@Test
	void fullPagePreservesCursorOrderAndDefaultSize() {
		when(families.findRelationIdByMemberId(requester)).thenReturn(family);
		when(categories.getCategoryTitle(CategoryId.of(4L))).thenReturn(CategoryTitle.of("title"));
		when(missions.findByFamilyRelationAndPhase(family, MissionPhase.IN_PROGRESS, Long.MAX_VALUE, 5))
			.thenReturn(List.of(mission(9), mission(8), mission(7), mission(6), mission(5)));
		var result = service.getInProgressMissions(requester, null, 0);
		assertEquals(List.of(9L, 8L, 7L, 6L, 5L), result.content().stream().map(item -> item.missionId()).toList());
		assertEquals(5L, result.nextCursor());
		assertTrue(result.hasNext());
		assertNull(result.content().get(0).rewardTitle());
	}

	@Test
	void emptyFinishedPageHasNoCursor() {
		when(families.findRelationIdByMemberId(requester)).thenReturn(family);
		when(missions.findByFamilyRelationAndPhase(family, MissionPhase.FINISHED, 10L, 2)).thenReturn(List.of());
		var result = service.getFinishedMissions(requester, 10L, 2);
		assertTrue(result.content().isEmpty());
		assertNull(result.nextCursor());
		assertFalse(result.hasNext());
	}

	@Test
	void detailAllowsNullNicknameButRejectsMissingMember() {
		when(missions.findById(9L)).thenReturn(mission(9));
		when(families.findRelationIdByMemberId(requester)).thenReturn(family);
		when(categories.getCategoryTitle(CategoryId.of(4L))).thenReturn(CategoryTitle.of("title"));
		when(members.getNickname(recipient)).thenReturn(null);
		when(members.getNickname(requester)).thenReturn("parent");
		var result = service.getMissionDetailById(requester, 9L);
		assertNull(result.recipientNickname());
		assertNull(result.rewardTitle());
		assertNull(result.rewardMessage());
		assertEquals("parent", result.requesterNickname());
		when(members.getNickname(requester)).thenThrow(BaseException.from(MissionErrorCode.MEMBER_NOT_FOUND));
		BaseException error = assertThrows(BaseException.class, () -> service.getMissionDetailById(requester, 9L));
		assertEquals(MissionErrorCode.MEMBER_NOT_FOUND.getCode(), error.getCode());
	}

	@Test
	void detailRejectsAnotherFamilyBeforeMemberLookup() {
		when(missions.findById(9L)).thenReturn(mission(9));
		when(families.findRelationIdByMemberId(requester)).thenReturn(FamilyRelationId.of(99L));
		BaseException error = assertThrows(BaseException.class, () -> service.getMissionDetailById(requester, 9L));
		assertEquals(MissionErrorCode.INVALID_FAMILY_RELATION_MEMBERS.getCode(), error.getCode());
		verifyNoInteractions(members);
	}
}
