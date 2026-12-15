package com.oneco.backend.StudyRecord.application.port.out;

import com.oneco.backend.StudyRecord.application.port.dto.DailyContentSnapshot;

public interface DailyContentQueryPort {
	DailyContentSnapshot loadDailyContentSnapshot(Long dailyContentId);
}
