package com.oneco.backend.StudyRecord.application.port.out;

import java.util.List;

import com.oneco.backend.StudyRecord.application.dto.result.NewsItemSummary;

public interface DailyContentNewsQueryPort {
	List<NewsItemSummary> loadNewsItemSummary(Long dailyContentId);
}
