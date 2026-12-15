package com.oneco.backend.StudyRecord.application.port.out;

import java.util.Optional;

import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;

/**
 * StudyRecord 저장/조회 Port
 * - 애그리거트 저장소
 */
public interface StudyRecordPersistencePort {
	/** 일치하는 학습 기록이 없으면 Optional.empty()를 반환한다. */
	Optional<StudyRecord> findByMemberIdAndDailyContentId(Long memberId, Long dailyContentId);

	/** 학습 기록과 시도 목록을 조회하며, 학습 기록이 없으면 Optional.empty()를 반환한다. */
	Optional<StudyRecord> findByIdWithAttempts(Long studyRecordId);

	/** 새 퀴즈 시도에 생성된 ID가 채워진 학습 기록을 반환한다. */
	StudyRecord save(StudyRecord studyRecord);
}
