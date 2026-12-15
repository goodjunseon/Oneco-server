package com.oneco.backend.StudyRecord.application.service;

import static com.oneco.backend.StudyRecord.application.port.dto.result.HomeDashboardResult.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

import com.oneco.backend.StudyRecord.application.dto.command.HistoryViewMode;
import com.oneco.backend.StudyRecord.application.dto.command.StartStudyCommand;
import com.oneco.backend.StudyRecord.application.dto.command.UpdateBookmarkCommand;
import com.oneco.backend.StudyRecord.application.dto.result.MemberItem;
import com.oneco.backend.StudyRecord.application.port.dto.ActiveMissionSnapshot;
import com.oneco.backend.StudyRecord.application.port.dto.DailyContentSnapshot;
import com.oneco.backend.StudyRecord.application.port.dto.DailyContentSummary;
import com.oneco.backend.StudyRecord.application.port.out.DailyContentHistoryQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.DailyContentQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.FamilyRelationQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.HomeDashboardCategoryReadPort;
import com.oneco.backend.StudyRecord.application.port.out.HomeDashboardDailyContentReadPort;
import com.oneco.backend.StudyRecord.application.port.out.HomeDashboardMissionReadPort;
import com.oneco.backend.StudyRecord.application.port.out.HomeDashboardStudyRecordReadPort;
import com.oneco.backend.StudyRecord.application.port.out.MissionQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.StudyRecordHistoryReadPort;
import com.oneco.backend.StudyRecord.application.port.out.StudyRecordPersistencePort;
import com.oneco.backend.StudyRecord.domain.exception.constant.StudyErrorCode;
import com.oneco.backend.StudyRecord.domain.studyRecord.QuizProgressStatus;
import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;
import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.dailycontent.domain.dailycontent.DailyContentId;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.FamilyRole;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.domain.mission.MissionId;

@ExtendWith(MockitoExtension.class)
class StudyRecordReadBehaviorTest {

	@Mock private StudyRecordPersistencePort studyRecords;
	@Mock private DailyContentQueryPort dailyContent;
	@Mock private DailyContentHistoryQueryPort historyContent;
	@Mock private StudyRecordHistoryReadPort historyRecords;
	@Mock private MissionQueryPort missions;
	@Mock private FamilyRelationQueryPort familyRelations;
	@Mock private HomeDashboardStudyRecordReadPort dashboardRecords;
	@Mock private HomeDashboardCategoryReadPort dashboardCategory;
	@Mock private HomeDashboardDailyContentReadPort dashboardContent;
	@Mock private HomeDashboardMissionReadPort dashboardMission;
	@InjectMocks private StartStudyService startStudy;
	@InjectMocks private HistoryService history;
	@InjectMocks private StudyRecordBookmarkService bookmark;
	@InjectMocks private GetHomeDashboardService dashboard;

	@Test
	void parentReadsOpenedContentWithoutCreatingStudyRecord() {
		when(dailyContent.loadDailyContentSnapshot(4L)).thenReturn(contentOnDay(2));
		when(missions.findActiveMission(10L, 3L)).thenReturn(Optional.of(new ActiveMissionSnapshot(1L, 3L, true, 2)));

		var result = startStudy.start(new StartStudyCommand(4L), 10L, FamilyRole.PARENT);

		assertNull(result.studyRecordId());
		assertNull(result.quizProgressStatus());
		assertFalse(result.newsUnlocked());
		assertEquals(4L, result.dailyContentId());
		verifyNoInteractions(studyRecords);
	}

	@Test
	void newChildRecordRequiresOpenedContent() {
		when(dailyContent.loadDailyContentSnapshot(4L)).thenReturn(contentOnDay(3));
		when(studyRecords.findByMemberIdAndDailyContentId(2L, 4L)).thenReturn(Optional.empty());
		when(missions.findActiveMission(2L, 3L)).thenReturn(Optional.of(new ActiveMissionSnapshot(1L, 3L, true, 2)));

		BaseException exception = assertThrows(BaseException.class,
			() -> startStudy.start(new StartStudyCommand(4L), 2L, FamilyRole.CHILD));

		assertEquals(StudyErrorCode.INVALID_STUDY_STATUS.getCode(), exception.getCode());
		verify(studyRecords, never()).save(any());
	}

	@Test
	void parentDashboardUsesChildRecordsAndPreservesProgress() {
		LocalDate monday = LocalDate.now().minusWeeks(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		when(dashboardMission.findLatestActiveMission(10L))
			.thenReturn(Optional.of(MissionResult.of(1L, 2L, 3L, "보상", monday, monday.plusDays(1))));
		when(dashboardCategory.findById(3L)).thenReturn(Optional.of(new CategoryResult(3L, "카테고리")));
		DailyContentResult first = DailyContentResult.of(4L, "첫 일차");
		DailyContentResult second = DailyContentResult.of(5L, "두 번째 일차");
		when(dashboardContent.findByCategoryIdAndDaySequence(3L, 2)).thenReturn(second);
		when(dashboardContent.findAllByCategoryIdOrderByDaySequence(3L)).thenReturn(List.of(first, second));
		StudyRecord completed = record(11L, 4L, monday);
		ReflectionTestUtils.setField(completed, "quizProgressStatus", QuizProgressStatus.RETRY_AVAILABLE);
		when(dashboardRecords.findByMemberIdAndMissionIdAndCategoryId(2L, 1L, 3L)).thenReturn(List.of(completed));

		var result = dashboard.getHomeDashboard(10L, null);

		assertEquals(50, result.progressPercentage());
		assertEquals(List.of(
			CalendarDateResult.of(monday, 4L, StudyStatusResult.COMPLETED),
			CalendarDateResult.of(monday.plusDays(1), 5L, StudyStatusResult.IN_PROGRESS)), result.dateList());
	}

	@Test
	void parentHistoryDefaultsToFirstChildAndUsesLastRecordAsCursor() {
		LocalDate latestDate = LocalDate.of(2026, 1, 5);
		LocalDate lastDate = latestDate.minusDays(1);
		List<MemberItem> children = List.of(new MemberItem(2L, "첫째"), new MemberItem(8L, "둘째"));
		when(familyRelations.findChildIdsByParentId(10L)).thenReturn(children);
		List<StudyRecord> records = List.of(record(11L, 4L, latestDate), record(10L, 5L, lastDate));
		when(historyRecords.findByLastStudyRecordIdAndMemberId(2L, null, null, 2))
			.thenReturn(new SliceImpl<>(records, PageRequest.of(0, 2), true));
		when(historyContent.findDailyContentSummariesByIds(List.of(4L, 5L)))
			.thenReturn(Map.of(4L, summary(4L), 5L, summary(5L)));

		var result = history.loadByRole(FamilyRole.PARENT, 10L, null, null, null, 2, HistoryViewMode.BOOKMARKED);

		assertEquals(children, result.memberItems());
		assertEquals(11L, result.historyItems().get(0).studyRecordId());
		assertEquals(10L, result.nextId());
		assertEquals(lastDate, result.nextSubmittedDate());
		assertTrue(result.hasNext());
	}

	@Test
	void childHistoryRespectsBookmarkFilterAndRejectsIncompleteCursor() {
		when(historyRecords.findBookmarkedByLastStudyRecordIdAndMemberId(2L, null, null, 2))
			.thenReturn(new SliceImpl<>(List.of()));

		var result = history.loadByRole(FamilyRole.CHILD, 2L, null, null, null, 2, HistoryViewMode.BOOKMARKED);
		assertTrue(result.historyItems().isEmpty());
		assertFalse(result.hasNext());
		var exception = assertThrows(BaseException.class,
			() -> history.loadByRole(FamilyRole.CHILD, 2L, null, null, LocalDate.now(), 2, HistoryViewMode.BOOKMARKED));
		assertEquals(StudyErrorCode.INVALID_CURSOR.getCode(), exception.getCode());
	}

	@Test
	void bookmarkRequiresChildRoleAndOwnership() {
		UpdateBookmarkCommand command = new UpdateBookmarkCommand(true, 11L);
		var parentError = assertThrows(BaseException.class,
			() -> bookmark.updateBookmark(command, 10L, FamilyRole.PARENT));
		assertEquals(StudyErrorCode.PARENT_CANNOT_BOOKMARK.getCode(), parentError.getCode());

		StudyRecord record = mock(StudyRecord.class);
		when(record.getMemberId()).thenReturn(MemberId.of(2L));
		when(studyRecords.findByIdWithAttempts(11L)).thenReturn(Optional.of(record));
		var otherChildError = assertThrows(BaseException.class,
			() -> bookmark.updateBookmark(command, 8L, FamilyRole.CHILD));
		assertEquals(StudyErrorCode.STUDY_RECORD_FORBIDDEN.getCode(), otherChildError.getCode());

		bookmark.updateBookmark(command, 2L, FamilyRole.CHILD);
		verify(record).updateBookmarked(true);
	}

	private DailyContentSnapshot contentOnDay(int day) {
		return new DailyContentSnapshot(4L, 3L, day, "제목", "본문", "요약", "키워드", "이미지");
	}

	private StudyRecord record(Long recordId, Long contentId, LocalDate date) {
		StudyRecord record = StudyRecord.openStudy(
			MissionId.of(1L), MemberId.of(2L), CategoryId.of(3L), DailyContentId.of(contentId));
		ReflectionTestUtils.setField(record, "id", recordId);
		ReflectionTestUtils.setField(record, "quizSubmittedDate", date);
		return record;
	}

	private DailyContentSummary summary(Long contentId) {
		return new DailyContentSummary(contentId, "제목", "요약", List.of());
	}
}
