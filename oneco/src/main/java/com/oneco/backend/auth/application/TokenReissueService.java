package com.oneco.backend.auth.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oneco.backend.auth.application.dto.TokenReissueResponse;
import com.oneco.backend.auth.application.port.in.TokenReissueUseCase;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.JwtErrorCode;
import com.oneco.backend.global.security.jwt.JwtTokenProvider;
import com.oneco.backend.member.application.port.out.MemberPersistencePort;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.exception.constant.MemberErrorCode;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TokenReissueService implements TokenReissueUseCase {

	private final JwtTokenProvider jwtTokenProvider;
	private final MemberPersistencePort memberPort;

	@Override
	@Transactional(readOnly = true)
	public TokenReissueResponse reissue(Claims refreshClaims) {
		Long memberId;
		try {
			memberId = Long.parseLong(refreshClaims.getSubject());
		} catch (NumberFormatException exception) {
			throw BaseException.from(JwtErrorCode.INVALID_TOKEN);
		}

		Member member = memberPort.findById(memberId)
			.orElseThrow(() -> BaseException.from(MemberErrorCode.MEMBER_NOT_FOUND));

		String access = jwtTokenProvider.createAccessToken(memberId, member.getFamilyRole().name());
		return new TokenReissueResponse(access);
	}
}
