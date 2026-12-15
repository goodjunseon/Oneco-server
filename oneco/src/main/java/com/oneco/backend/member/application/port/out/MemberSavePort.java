package com.oneco.backend.member.application.port.out;

import com.oneco.backend.member.domain.Member;

public interface MemberSavePort {

	Member save(Member member);
}
