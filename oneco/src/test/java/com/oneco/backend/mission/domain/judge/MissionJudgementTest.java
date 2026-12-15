package com.oneco.backend.mission.domain.judge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.mission.domain.exception.MissionErrorCode;
import com.oneco.backend.mission.domain.judge.dto.MissionFailureJudgement;
import com.oneco.backend.mission.domain.judge.dto.MissionProgressSnapshot;
import com.oneco.backend.mission.domain.judge.dto.MissionSuccessJudgement;
import com.oneco.backend.mission.domain.policy.MissionFailurePolicy;
import com.oneco.backend.mission.domain.policy.MissionSuccessPolicy;

class MissionJudgementTest {

	private final MissionJudgementService service =
		new MissionJudgementService(new MissionSuccessPolicy(), new MissionFailurePolicy());

	@Test
	void tenKeywordsRequireThirtyQuizzesAndAtLeastTwentyFourCorrect() {
		MissionProgressSnapshot justPassed = progress(10, 10, 30, 24);
		assertEquals(30, justPassed.requiredQuizCount());
		assertEquals(MissionSuccessJudgement.success(0.8), service.judgeSuccess(justPassed));
		assertEquals(MissionSuccessJudgement.fail("정답률이 0.8보다 낮습니다.", 23.0 / 30),
			service.judgeSuccess(progress(10, 10, 30, 23)));
	}

	@Test
	void successAccuracyUsesAllSolvedQuizzes() {
		assertEquals(MissionSuccessJudgement.fail("정답률이 0.8보다 낮습니다.", 24.0 / 31),
			service.judgeSuccess(progress(10, 10, 31, 24)));
		assertEquals(MissionSuccessJudgement.success(25.0 / 31),
			service.judgeSuccess(progress(10, 10, 31, 25)));
	}

	@Test
	void successRequiresEveryKeywordAndQuizEvenWithPerfectAccuracy() {
		assertEquals(MissionSuccessJudgement.fail("모든 키워드를 학습하지 않았습니다.", 1.0),
			service.judgeSuccess(progress(10, 9, 30, 30)));
		assertEquals(MissionSuccessJudgement.fail("모든 퀴즈를 풀지 않았습니다.", 1.0),
			service.judgeSuccess(progress(10, 10, 29, 29)));
	}

	@Test
	void sixWrongAnswersAreAllowedButSevenCauseImmediateFailure() {
		assertEquals(MissionFailureJudgement.pass(6, 6), service.judgeFailure(progress(10, 0, 0, 0)));
		assertEquals(MissionFailureJudgement.pass(6, 0), service.judgeFailure(progress(10, 2, 10, 4)));
		assertEquals(MissionFailureJudgement.fail("허용 오답 수를 초과했습니다.", 6, -1),
			service.judgeFailure(progress(10, 2, 10, 3)));
	}

	@Test
	void oneKeywordRequiresAllThreeAnswersToBeCorrect() {
		assertEquals(MissionSuccessJudgement.success(1.0), service.judgeSuccess(progress(1, 1, 3, 3)));
		assertEquals(MissionSuccessJudgement.fail("정답률이 0.8보다 낮습니다.", 2.0 / 3),
			service.judgeSuccess(progress(1, 1, 3, 2)));
		assertEquals(MissionFailureJudgement.pass(0, 0), service.judgeFailure(progress(1, 0, 1, 1)));
		assertEquals(MissionFailureJudgement.fail("허용 오답 수를 초과했습니다.", 0, -1),
			service.judgeFailure(progress(1, 0, 1, 0)));
	}

	@Test
	void earlyFailureRejectsMissingQuizzesAndNegativeWrongAnswerCount() {
		var missing = assertThrows(BaseException.class, () -> service.judgeFailure(progress(0, 0, 0, 0)));
		var negative = assertThrows(BaseException.class, () -> service.judgeFailure(progress(1, 0, 2, 3)));

		assertEquals(MissionErrorCode.INVALID_MISSION_JUDGE.getCode(), missing.getCode());
		assertEquals(MissionErrorCode.INVALID_MISSION_JUDGE.getCode(), negative.getCode());
	}

	private MissionProgressSnapshot progress(int keywords, int learned, int solved, int correct) {
		return new MissionProgressSnapshot(keywords, learned, solved, correct);
	}
}
