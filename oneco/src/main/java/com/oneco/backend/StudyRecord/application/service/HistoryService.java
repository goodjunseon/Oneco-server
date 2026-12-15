package com.oneco.backend.StudyRecord.application.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oneco.backend.StudyRecord.application.dto.command.HistoryViewMode;
import com.oneco.backend.StudyRecord.application.dto.result.HistoryItem;
import com.oneco.backend.StudyRecord.application.dto.result.HistoryResult;
import com.oneco.backend.StudyRecord.application.dto.result.MemberItem;
import com.oneco.backend.StudyRecord.application.port.dto.DailyContentSummary;
import com.oneco.backend.StudyRecord.application.port.in.StudyRecordHistoryUseCase;
import com.oneco.backend.StudyRecord.application.port.out.DailyContentHistoryQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.FamilyRelationQueryPort;
import com.oneco.backend.StudyRecord.application.port.out.StudyRecordHistoryReadPort;
import com.oneco.backend.StudyRecord.domain.exception.constant.StudyErrorCode;
import com.oneco.backend.StudyRecord.domain.studyRecord.StudyRecord;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.FamilyRole;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Service
public class HistoryService implements StudyRecordHistoryUseCase {

	private final StudyRecordHistoryReadPort studyRecordHistoryReadPort;
	private final DailyContentHistoryQueryPort dailyContentHistoryQueryPort;
	private final FamilyRelationQueryPort familyRelationQueryPort;

	@Override
	@Transactional(readOnly = true)
	public HistoryResult loadByRole(
		FamilyRole role,
		Long memberId,
		Long childId,
		Long lastStudyRecordId,
		LocalDate lastSubmittedDate,
		int size,
		HistoryViewMode viewMode
	) {
		if (lastSubmittedDate != null && lastStudyRecordId == null) {
			throw BaseException.from(StudyErrorCode.INVALID_CURSOR);
		}

		Optional<HistoryTarget> target = resolveTarget(role, memberId, childId);
		if (target.isEmpty()) {
			return emptyHistory(List.of());
		}

		HistoryTarget selected = target.get();
		Slice<StudyRecord> page = role == FamilyRole.CHILD && viewMode == HistoryViewMode.BOOKMARKED
			? studyRecordHistoryReadPort.findBookmarkedByLastStudyRecordIdAndMemberId(
				selected.memberId(), lastStudyRecordId, lastSubmittedDate, size)
			: studyRecordHistoryReadPort.findByLastStudyRecordIdAndMemberId(
				selected.memberId(), lastStudyRecordId, lastSubmittedDate, size);

		return buildHistoryResult(page, selected.children());
	}

	private Optional<HistoryTarget> resolveTarget(FamilyRole role, Long memberId, Long childId) {
		if (role == FamilyRole.CHILD) {
			return Optional.of(new HistoryTarget(memberId, List.of()));
		}
		if (role != FamilyRole.PARENT) {
			throw BaseException.from(StudyErrorCode.INVALID_FAMILY_ROLE);
		}

		List<MemberItem> children = familyRelationQueryPort.findChildIdsByParentId(memberId);
		if (childId == null) {
			return children.isEmpty()
				? Optional.empty()
				: Optional.of(new HistoryTarget(children.get(0).memberId(), children));
		}
		if (children.stream().noneMatch(child -> childId.equals(child.memberId()))) {
			throw BaseException.from(StudyErrorCode.INVALID_CHILD_ACCESS);
		}
		return Optional.of(new HistoryTarget(childId, children));
	}

	private HistoryResult buildHistoryResult(Slice<StudyRecord> page, List<MemberItem> children) {
		List<StudyRecord> records = page.getContent();
		if (records.isEmpty()) {
			return emptyHistory(children);
		}

		List<Long> contentIds = records.stream().map(record -> record.getDailyContentId().getValue()).distinct().toList();
		Map<Long, DailyContentSummary> summaries = dailyContentHistoryQueryPort.findDailyContentSummariesByIds(contentIds);
		List<HistoryItem> items = records.stream().map(record -> {
			DailyContentSummary summary = summaries.get(record.getDailyContentId().getValue());
			if (summary == null) {
				throw BaseException.from(StudyErrorCode.DAILY_CONTENT_NOT_FOUND);
			}
			return new HistoryItem(record.getId(), record.getQuizSubmittedDate(), record.isBookmarked(), summary);
		}).toList();

		boolean hasNext = page.hasNext();
		StudyRecord last = records.get(records.size() - 1);
		return new HistoryResult(
			hasNext, hasNext ? last.getId() : null, hasNext ? last.getQuizSubmittedDate() : null, children, items);
	}

	private HistoryResult emptyHistory(List<MemberItem> children) {
		return new HistoryResult(false, null, null, children, List.of());
	}

	private record HistoryTarget(Long memberId, List<MemberItem> children) {
	}
}
