package com.oneco.backend.mission.application.dto;

public record MissionSummaryResult(
	Long missionId,
	String categoryTitle,
	String rewardTitle,
	String missionStatus
) {
}
