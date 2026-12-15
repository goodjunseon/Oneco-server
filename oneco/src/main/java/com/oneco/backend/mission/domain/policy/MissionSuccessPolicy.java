package com.oneco.backend.mission.domain.policy;

import org.springframework.stereotype.Component;

import com.oneco.backend.mission.domain.judge.dto.MissionProgressSnapshot;
import com.oneco.backend.mission.domain.judge.dto.MissionSuccessJudgement;

@Component
public class MissionSuccessPolicy {
	// 미션 성공은 다음 조건을 모두 만족해야한다.
	// 1. 키워드 N개를 모두 학습하였는가?
	// 2. 퀴즈 3*N개를 모두 풀었는가
	// 3. 정답률이 80% 이상인가?

	private static final double MIN_SUCCESS_RATE = 0.8;

	public MissionSuccessJudgement isMissionSuccessful(MissionProgressSnapshot snapshot) {
		double accuracy = snapshot.accuracy();

		// 1. 키워드 N개를 모두 학습하였는가?
		if (snapshot.learnedKeywords() < snapshot.totalKeywords()) {
			return MissionSuccessJudgement.fail("모든 키워드를 학습하지 않았습니다.", accuracy);
		}
		// 2. 퀴즈 3*N개를 모두 풀었는가?
		if (snapshot.solvedQuizCount() < snapshot.requiredQuizCount()) {
			return MissionSuccessJudgement.fail("모든 퀴즈를 풀지 않았습니다.", accuracy);
		}
		// 3. 정답률이 80% 이상인가?
		if (accuracy < MIN_SUCCESS_RATE) {
			return MissionSuccessJudgement.fail("정답률이 " + MIN_SUCCESS_RATE + "보다 낮습니다.", accuracy);
		}

		return MissionSuccessJudgement.success(accuracy);
	}

	static int requiredCorrectAnswers(int quizCount) {
		return (int) Math.ceil(quizCount * MIN_SUCCESS_RATE);
	}
}
