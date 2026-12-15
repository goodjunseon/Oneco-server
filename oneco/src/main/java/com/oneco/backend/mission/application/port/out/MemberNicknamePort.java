package com.oneco.backend.mission.application.port.out;

import com.oneco.backend.member.domain.MemberId;

public interface MemberNicknamePort {
	String getNickname(MemberId memberId);
}
