package com.oneco.backend.auth.application;

import java.net.URI;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;
import com.oneco.backend.auth.application.dto.VerifiedSocialProfile;
import com.oneco.backend.auth.application.port.in.KakaoLoginUseCase;
import com.oneco.backend.auth.application.port.out.SocialAccountLookupPort;
import com.oneco.backend.auth.application.port.out.SocialAccountSavePort;
import com.oneco.backend.auth.application.port.out.SocialLoginPort;
import com.oneco.backend.auth.domain.oauth.SocialAccount;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.GlobalErrorCode;
import com.oneco.backend.global.security.jwt.JwtTokenProvider;
import com.oneco.backend.member.application.port.out.MemberSavePort;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.MemberStatus;
import com.oneco.backend.member.domain.SystemRole;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService implements KakaoLoginUseCase {

	private final SocialLoginPort socialLogin;
	private final SocialAccountLookupPort socialAccountLookup;
	private final SocialAccountSavePort socialAccountSave;
	private final MemberSavePort memberSave;
	private final JwtTokenProvider jwtTokenProvider;

	@Override
	public URI authorizationUri(String state) {
		return socialLogin.authorizationUri(state);
	}

	@Override
	@Transactional
	public KakaoLoginResponse loginWithKakao(String code, String state, String expectedState) {
		if (expectedState == null || !expectedState.equals(state)) {
			throw BaseException.from(GlobalErrorCode.INVALID_OAUTH_STATE);
		}

		VerifiedSocialProfile profile = socialLogin.verify(code);
		SocialSubject subject = profile.subject();
		return socialAccountLookup.findByProviderAndSocialAccountId(subject.provider(), subject.socialAccountId())
			.map(SocialAccount::getMember)
			.map(member -> loginExistingMember(member, subject))
			.orElseGet(() -> createMember(profile));
	}

	private KakaoLoginResponse loginExistingMember(Member member, SocialSubject subject) {
		if (member.getStatus() == MemberStatus.ONBOARDING) {
			return onboardingResponse(subject);
		}
		Long memberId = member.getId();
		String access = jwtTokenProvider.createAccessToken(memberId, member.getFamilyRole().name());
		String refresh = jwtTokenProvider.createRefreshToken(memberId);
		return KakaoLoginResponse.existing(access, refresh);
	}

	private KakaoLoginResponse createMember(VerifiedSocialProfile profile) {
		Member member = memberSave.save(
			Member.createForOnboarding(profile.profileImageUrl(), profile.nickname(), SystemRole.USER));
		SocialSubject subject = profile.subject();
		socialAccountSave.save(SocialAccount.create(member, subject.provider(), subject.socialAccountId()));
		return onboardingResponse(subject);
	}

	private KakaoLoginResponse onboardingResponse(SocialSubject subject) {
		return KakaoLoginResponse.onboarding(jwtTokenProvider.createOnboardingToken(subject.encoded()));
	}
}
