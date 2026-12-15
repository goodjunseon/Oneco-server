package com.oneco.backend.StudyRecord.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.oneco.backend.StudyRecord.application.dto.command.SubmitQuizSubmissionCommand;
import com.oneco.backend.StudyRecord.application.port.dto.QuizForGrading;
import com.oneco.backend.StudyRecord.application.port.out.DailyContentNewsQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.QuizQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.StudyRecordPersistencePort;
import com.oneco.backend.StudyRecord.domain.exception.constant.StudyErrorCode;
import com.oneco.backend.StudyRecord.domain.quizAttempt.CorrectCount;
import com.oneco.backend.StudyRecord.domain.quizAttempt.QuizAttempt;
import com.oneco.backend.StudyRecord.domain.studyRecord.QuizProgressStatus;
import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;
import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.dailycontent.domain.dailycontent.DailyContentId;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.domain.mission.MissionId;

@ExtendWith(MockitoExtension.class)
class QuizSubmissionBehaviorTest {

	private static final List<Long> QUIZ_IDS = List.of(30L, 10L, 20L);
	private static final Map<Long, Integer> WRONG_ANSWERS = Map.of(10L, 0, 20L, 0, 30L, 0);

	@Mock private StudyRecordPersistencePort studyRecords;
	@Mock private QuizQueryPort quizzes;
	@Mock private DailyContentNewsQueryPort dailyContent;
	@InjectMocks private SubmitQuizSubmissionService service;

	@Test
	void submissionRejectsUnissuedAndMissingIdsWithExistingErrorCode() {
		StudyRecord record = openStudy();
		startAttempt(record, 6L);
		stubGrading(record);

		for (Map<Long, Integer> answers : List.of(Map.of(30L, 0), Map.of(30L, 0, 10L, 0, 99L, 0))) {
			var failure = assertThrows(BaseException.class,
				() -> service.submit(new SubmitQuizSubmissionCommand(answers, 5L, 6L), 2L));
			assertEquals(StudyErrorCode.QUIZ_ID_MISMATCH.getCode(), failure.getCode());
		}
		var directDomainFailure = assertThrows(BaseException.class,
			() -> record.submitQuizAttempt(6L, Map.of(30L, 0), CorrectCount.of(1)));
		assertEquals(StudyErrorCode.INVALID_QUIZ_SUBMISSION.getCode(), directDomainFailure.getCode());
		assertNull(record.getQuizSubmittedDate());
		verify(studyRecords, never()).save(any());
	}

	@Test
	void perfectFirstSubmissionUnlocksNewsAndPreservesRemainingCount() {
		StudyRecord record = openStudy();
		startAttempt(record, 6L);
		stubGrading(record);
		when(studyRecords.save(record)).thenReturn(record);

		var result = service.submit(new SubmitQuizSubmissionCommand(Map.of(30L, 1, 10L, 1, 20L, 1), 5L, 6L), 2L);

		assertEquals(QuizProgressStatus.PASSED, result.quizProgressStatus());
		assertEquals(1, result.remainingAttempts());
		assertTrue(result.newsUnlocked());
		assertEquals(LocalDate.now(), record.getQuizSubmittedDate());
	}

	@Test
	void firstAndSecondFailedSubmissionsPreserveRemainingCountAndNewsUnlock() {
		StudyRecord record = openStudy();
		startAttempt(record, 6L);
		stubGrading(record);
		when(studyRecords.save(record)).thenReturn(record);

		var first = service.submit(new SubmitQuizSubmissionCommand(WRONG_ANSWERS, 5L, 6L), 2L);
		assertEquals(QuizProgressStatus.RETRY_AVAILABLE, first.quizProgressStatus());
		assertEquals(1, first.remainingAttempts());
		assertFalse(first.newsUnlocked());
		assertEquals(LocalDate.now(), record.getQuizSubmittedDate());

		startAttempt(record, 7L);
		var second = service.submit(new SubmitQuizSubmissionCommand(WRONG_ANSWERS, 5L, 7L), 2L);
		assertEquals(QuizProgressStatus.FAILED, second.quizProgressStatus());
		assertEquals(0, second.remainingAttempts());
		assertTrue(second.newsUnlocked());
	}

	private StudyRecord openStudy() {
		return StudyRecord.openStudy(MissionId.of(1L), MemberId.of(2L), CategoryId.of(3L), DailyContentId.of(4L));
	}

	private void startAttempt(StudyRecord record, Long attemptId) {
		QuizAttempt attempt = record.startQuizAttempt(QUIZ_IDS);
		ReflectionTestUtils.setField(attempt, "id", attemptId);
	}

	private void stubGrading(StudyRecord record) {
		when(studyRecords.findByIdWithAttempts(5L)).thenReturn(Optional.of(record));
		when(quizzes.loadQuizzesForGradingByIds(QUIZ_IDS)).thenReturn(QUIZ_IDS.stream()
			.map(id -> new QuizForGrading(id, 1, List.of("오답", "정답")))
			.toList());
	}
}
