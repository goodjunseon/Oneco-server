package com.oneco.backend.StudyRecord.application.port.out;

import java.util.List;

import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;

public interface HomeDashboardStudyRecordReadPort {
	List<StudyRecord> findByMemberIdAndMissionIdAndCategoryId(Long memberId, Long missionId, Long categoryId);
}
