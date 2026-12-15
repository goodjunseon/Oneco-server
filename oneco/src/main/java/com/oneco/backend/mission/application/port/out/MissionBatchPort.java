package com.oneco.backend.mission.application.port.out;

import java.time.LocalDate;
import java.util.List;

import com.oneco.backend.mission.domain.mission.Mission;

public interface MissionBatchPort {
	List<Mission> findAllOverdueMissions(LocalDate today);

	List<Mission> findAllMissionsStartingToday(LocalDate today);
}
