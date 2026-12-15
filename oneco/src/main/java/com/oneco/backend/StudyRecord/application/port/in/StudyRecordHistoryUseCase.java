package com.oneco.backend.StudyRecord.application.port.in;

import java.time.LocalDate;

import com.oneco.backend.StudyRecord.application.dto.command.HistoryViewMode;
import com.oneco.backend.StudyRecord.application.dto.result.HistoryResult;
import com.oneco.backend.member.domain.FamilyRole;

public interface StudyRecordHistoryUseCase {
	HistoryResult loadByRole(
		FamilyRole role, Long memberId, Long childId, Long lastStudyRecordId,
		LocalDate lastSubmittedDate, int size, HistoryViewMode viewMode);
}
