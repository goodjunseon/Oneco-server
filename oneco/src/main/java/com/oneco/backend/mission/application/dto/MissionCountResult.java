package com.oneco.backend.mission.application.dto;

public record MissionCountResult(
	long totalMissionCount,
	long inProgressMissionCount,
	long finishedMissionCount
) {
}
