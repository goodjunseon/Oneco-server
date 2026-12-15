package com.oneco.backend.mission.domain.mission;

import java.util.Arrays;
import java.util.List;

public enum MissionPhase {
	IN_PROGRESS,
	FINISHED;

	public List<MissionStatus> statuses() {
		return Arrays.stream(MissionStatus.values()).filter(status -> status.getPhase() == this).toList();
	}
}
