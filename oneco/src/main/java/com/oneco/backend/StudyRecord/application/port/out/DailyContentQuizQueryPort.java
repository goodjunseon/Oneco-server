package com.oneco.backend.StudyRecord.application.port.out;

import com.oneco.backend.StudyRecord.application.port.dto.DailyContentWithQuizzesSnapshot;

public interface DailyContentQuizQueryPort {
	DailyContentWithQuizzesSnapshot loadDailyContentWithQuizzes(Long dailyContentId);
}
