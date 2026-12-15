package com.oneco.backend.StudyRecord.application.port.in;

import com.oneco.backend.StudyRecord.application.dto.command.UpdateBookmarkCommand;
import com.oneco.backend.member.domain.FamilyRole;

public interface StudyRecordBookmarkUseCase {
	void updateBookmark(UpdateBookmarkCommand command, Long memberId, FamilyRole familyRole);
}
