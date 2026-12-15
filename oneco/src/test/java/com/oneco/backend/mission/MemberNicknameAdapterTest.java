package com.oneco.backend.mission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.MemberId;
import com.oneco.backend.member.domain.SystemRole;
import com.oneco.backend.member.infrastructure.persistence.MemberJpaRepository;
import com.oneco.backend.mission.domain.exception.MissionErrorCode;
import com.oneco.backend.mission.infrastructure.MemberNicknameAdapter;

class MemberNicknameAdapterTest {
	@Test
	void distinguishesNullNicknameFromMissingMember() {
		MemberJpaRepository repository = mock(MemberJpaRepository.class);
		MemberNicknameAdapter adapter = new MemberNicknameAdapter(repository);
		when(repository.findById(1L)).thenReturn(Optional.of(Member.createForOnboarding(null, null, SystemRole.USER)));
		when(repository.findById(2L)).thenReturn(Optional.empty());
		assertNull(adapter.getNickname(MemberId.of(1L)));
		BaseException error = assertThrows(BaseException.class, () -> adapter.getNickname(MemberId.of(2L)));
		assertEquals(MissionErrorCode.MEMBER_NOT_FOUND.getCode(), error.getCode());
	}
}
