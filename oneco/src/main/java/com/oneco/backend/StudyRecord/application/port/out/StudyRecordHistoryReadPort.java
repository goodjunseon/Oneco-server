package com.oneco.backend.StudyRecord.application.port.out;

import java.time.LocalDate;

import org.springframework.data.domain.Slice;

import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;

public interface StudyRecordHistoryReadPort {
	Slice<StudyRecord> findByLastStudyRecordIdAndMemberId(
		Long memberId,
		Long lastStudyRecordId,
		LocalDate lastSubmittedDate,
		int size);

	Slice<StudyRecord> findBookmarkedByLastStudyRecordIdAndMemberId(
		Long memberId,
		Long lastStudyRecordId,
		LocalDate lastSubmittedDate,
		int size
	);
}
