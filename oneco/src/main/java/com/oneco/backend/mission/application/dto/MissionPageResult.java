package com.oneco.backend.mission.application.dto;

import java.util.List;

public record MissionPageResult(List<MissionSummaryResult> content, Long nextCursor, boolean hasNext) {
}
