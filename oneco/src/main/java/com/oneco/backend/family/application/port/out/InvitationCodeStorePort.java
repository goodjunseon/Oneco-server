package com.oneco.backend.family.application.port.out;

import java.time.Duration;
import java.util.Optional;

import com.oneco.backend.member.domain.MemberId;

public interface InvitationCodeStorePort {
	void save(String code, MemberId inviterId, Duration ttl);

	Optional<MemberId> findInviterId(String code);

	Optional<String> findCodeByInviterId(MemberId inviterId);

	Optional<Long> getRemainingSeconds(String code);
}
