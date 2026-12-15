package com.oneco.backend.StudyRecord.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.oneco.backend.StudyRecord.application.dto.command.StartQuizAttemptCommand;
import com.oneco.backend.StudyRecord.application.dto.result.QuizView;
import com.oneco.backend.StudyRecord.application.dto.result.StartQuizAttemptResult;
import com.oneco.backend.StudyRecord.application.port.dto.DailyContentWithQuizzesSnapshot;
import com.oneco.backend.StudyRecord.application.port.dto.QuizSnapshot;
import com.oneco.backend.StudyRecord.application.port.out.DailyContentQuizQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.QuizQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.StudyRecordPersistencePort;
import com.oneco.backend.StudyRecord.domain.exception.constant.StudyErrorCode;
import com.oneco.backend.StudyRecord.domain.quizAttempt.CorrectCount;
import com.oneco.backend.StudyRecord.domain.studyRecord.QuizProgressStatus;
import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;
import com.oneco.backend.category.domain.category.CategoryId;
import com.oneco.backend.dailycontent.domain.dailycontent.DailyContentId;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.mission.domain.mission.MissionId;

@ExtendWith(MockitoExtension.class)
class StartQuizAttemptServiceTest {

	private static final List<Long> QUIZ_IDS = List.of(30L, 10L, 20L);
	private static final StartQuizAttemptCommand COMMAND = StartQuizAttemptCommand.with(5L);
	private static final Map<Long, Integer> ANSWERS = Map.of(30L, 0, 10L, 0, 20L, 0);

	@Mock
	private DailyContentQuizQueryPort dailyContentQuizQueryPort;
	@Mock
	private QuizQueryPort quizQueryPort;
	@Mock
	private StudyRecordPersistencePort studyRecordPersistencePort;

	@InjectMocks
	private StartQuizAttemptService startQuizAttemptService;

	private final StudyRecord studyRecord = StudyRecord.openStudy(
		MissionId.of(1L), MemberId.of(2L), CategoryId.of(3L), DailyContentId.of(4L));

	@Test
	void firstAttemptReturnsSavedIdAndQuizzesInContentOrder() {
		stubStudyRecord();
		List<QuizSnapshot> quizzes = List.of(
			new QuizSnapshot(30L, "첫 번째 문제", 1, List.of("보기")),
			new QuizSnapshot(10L, "두 번째 문제", 2, List.of("보기")),
			new QuizSnapshot(20L, "세 번째 문제", 3, List.of("보기")));
		when(dailyContentQuizQueryPort.loadDailyContentWithQuizzes(4L))
			.thenReturn(new DailyContentWithQuizzesSnapshot(null, quizzes));
		stubSave();

		StartQuizAttemptResult result = startQuizAttemptService.start(COMMAND, 2L);

		var persistence = inOrder(studyRecordPersistencePort);
		persistence.verify(studyRecordPersistencePort).findByIdWithAttempts(5L);
		persistence.verify(studyRecordPersistencePort).save(studyRecord);
		assertEquals(QuizProgressStatus.IN_PROGRESS, result.quizProgressStatus());
		assertEquals(1, result.attempt().attemptNo());
		assertEquals(91L, result.attempt().attemptId());
		assertEquals(1, result.remainingAttempts());
		assertEquals(QUIZ_IDS, studyRecord.getAttempts().get(0).getQuizIds());
		assertEquals(QUIZ_IDS, result.quizzes().stream().map(QuizView::quizId).toList());
		verifyNoInteractions(quizQueryPort);
	}

	@Test
	void retryReusesFailedAttemptQuizzesInTheSameOrder() {
		submitAttempt(91L, 2);
		stubStudyRecord();
		stubSave();
		List<QuizView> views = QUIZ_IDS.stream().map(id -> new QuizView(id, "문제", List.of("보기"))).toList();
		when(quizQueryPort.loadQuizzesByIds(QUIZ_IDS)).thenReturn(views);

		StartQuizAttemptResult result = startQuizAttemptService.start(COMMAND, 2L);

		assertEquals(2, result.attempt().attemptNo());
		assertEquals(92L, result.attempt().attemptId());
		assertEquals(0, result.remainingAttempts());
		assertEquals(views, result.quizzes());
		assertEquals(QUIZ_IDS, studyRecord.getAttempts().get(1).getQuizIds());
		verifyNoInteractions(dailyContentQuizQueryPort);
	}

	@Test
	void domainDecidesRetryQuizIdsEvenWhenCallerProvidesDifferentIds() {
		submitAttempt(91L, 2);

		var retry = studyRecord.startQuizAttempt(List.of(1L, 2L, 3L));

		assertEquals(QUIZ_IDS, retry.getQuizIds());
		assertEquals(StudyErrorCode.INVALID_STUDY_STATUS.getCode(),
			assertThrows(BaseException.class, studyRecord::retryQuizIds).getCode());
	}

	@Test
	void missingRecordThrowsWithoutSaving() {
		when(studyRecordPersistencePort.findByIdWithAttempts(5L)).thenReturn(Optional.empty());
		assertRejected(2L, StudyErrorCode.STUDY_RECORD_NOT_FOUND);
	}

	@Test
	void onlyOwnerCanStartQuiz() {
		stubStudyRecord();
		assertRejected(3L, StudyErrorCode.UNAUTHORIZED_ACCESS);
	}

	@Test
	void duplicateStartPreservesServiceErrorCode() {
		stubStudyRecord();
		studyRecord.startQuizAttempt(QUIZ_IDS);

		assertEquals("STUDY_409_1", assertRejected(2L, StudyErrorCode.INVALID_STUDY_STATUS).getCode());
	}

	@Test
	void passedStudyCannotBeStartedAgain() {
		stubStudyRecord();
		submitAttempt(91L, 3);
		assertRejected(2L, StudyErrorCode.INVALID_STUDY_STATUS);
	}

	@Test
	void studyCannotBeStartedAfterSecondFailure() {
		stubStudyRecord();
		submitAttempt(91L, 2);
		submitAttempt(92L, 1);
		assertRejected(2L, StudyErrorCode.INVALID_STUDY_STATUS);
	}

	private void stubStudyRecord() {
		when(studyRecordPersistencePort.findByIdWithAttempts(5L)).thenReturn(Optional.of(studyRecord));
	}

	private void stubSave() {
		when(studyRecordPersistencePort.save(studyRecord)).thenAnswer(invocation -> {
			var attempts = studyRecord.getAttempts();
			ReflectionTestUtils.setField(attempts.get(attempts.size() - 1), "id", 90L + attempts.size());
			return studyRecord;
		});
	}

	private void submitAttempt(long attemptId, int correctAnswers) {
		var attempt = studyRecord.startQuizAttempt(QUIZ_IDS);
		ReflectionTestUtils.setField(attempt, "id", attemptId);
		studyRecord.submitQuizAttempt(attemptId, ANSWERS, CorrectCount.of(correctAnswers));
	}

	private BaseException assertRejected(Long memberId, StudyErrorCode expected) {
		BaseException exception = assertThrows(BaseException.class, () -> startQuizAttemptService.start(COMMAND, memberId));
		assertEquals(expected.getCode(), exception.getCode());
		assertEquals(expected.getHttpStatus(), exception.getHttpStatus());
		verify(studyRecordPersistencePort, never()).save(any());
		verifyNoInteractions(dailyContentQuizQueryPort, quizQueryPort);
		return exception;
	}
}
