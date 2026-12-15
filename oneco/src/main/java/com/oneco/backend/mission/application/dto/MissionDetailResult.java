package com.oneco.backend.mission.application.dto;

import java.time.LocalDate;

public record MissionDetailResult(
	Long missionId,
	String categoryTitle,
	String rewardTitle,
	String rewardMessage,
	LocalDate startDate,
	LocalDate endDate,
	String missionStatus,
	Long memberId,
	Long recipientId,
	Long requesterId,
	String recipientNickname,
	String requesterNickname
) {
}
