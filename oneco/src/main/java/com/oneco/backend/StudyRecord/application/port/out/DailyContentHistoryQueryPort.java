package com.oneco.backend.StudyRecord.application.port.out;

import java.util.List;
import java.util.Map;

import com.oneco.backend.StudyRecord.application.port.dto.DailyContentSummary;

public interface DailyContentHistoryQueryPort {
	Map<Long, DailyContentSummary> findDailyContentSummariesByIds(List<Long> dailyContentIds);
}
