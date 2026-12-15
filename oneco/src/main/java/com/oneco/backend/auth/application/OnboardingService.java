package com.oneco.backend.auth.application;

import java.util.Objects;

import org.springframework.stereotype.Service;

import com.oneco.backend.auth.application.dto.OnboardingRequest;
import com.oneco.backend.auth.application.dto.TokensResponse;
import com.oneco.backend.auth.application.port.in.OnboardingUseCase;
import com.oneco.backend.auth.application.port.out.SocialAccountLookupPort;
import com.oneco.backend.auth.domain.oauth.SocialAccount;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.security.jwt.JwtTokenProvider;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.exception.constant.MemberErrorCode;

import io.jsonwebtoken.Claims;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OnboardingService implements OnboardingUseCase {

	private final JwtTokenProvider jwtTokenProvider;
	private final SocialAccountLookupPort socialAccountLookup;

	@Override
	@Transactional
	public TokensResponse complete(Claims claims, OnboardingRequest request) {
		Objects.requireNonNull(claims, "claims must not be null");
		Objects.requireNonNull(request, "request must not be null");

		SocialSubject subject = SocialSubject.parse(claims.getSubject());
		Member member = socialAccountLookup.findByProviderAndSocialAccountId(subject.provider(), subject.socialAccountId())
			.map(SocialAccount::getMember)
			.orElseThrow(() -> BaseException.from(MemberErrorCode.SOCIAL_ACCOUNT_NOT_FOUND));

		member.completeOnboarding(request.familyRole());
		Long memberId = member.getId();
		String access = jwtTokenProvider.createAccessToken(memberId, member.getFamilyRole().name());
		String refresh = jwtTokenProvider.createRefreshToken(memberId);
		return new TokensResponse(access, refresh);
	}
}
