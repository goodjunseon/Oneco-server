package com.oneco.backend.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.oneco.backend.auth.application.AuthService;
import com.oneco.backend.auth.application.SocialSubject;
import com.oneco.backend.auth.application.dto.KakaoLoginResponse;
import com.oneco.backend.auth.application.dto.VerifiedSocialProfile;
import com.oneco.backend.auth.application.port.out.SocialAccountLookupPort;
import com.oneco.backend.auth.application.port.out.SocialAccountSavePort;
import com.oneco.backend.auth.application.port.out.SocialLoginPort;
import com.oneco.backend.auth.domain.oauth.SocialAccount;
import com.oneco.backend.auth.domain.oauth.SocialProvider;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.GlobalErrorCode;
import com.oneco.backend.global.security.jwt.JwtTokenProvider;
import com.oneco.backend.member.application.port.out.MemberSavePort;
import com.oneco.backend.member.domain.FamilyRole;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.MemberStatus;
import com.oneco.backend.member.domain.SystemRole;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	private static final SocialSubject SUBJECT = new SocialSubject(SocialProvider.KAKAO, "account-123");

	@Mock
	private SocialLoginPort socialLogin;
	@Mock
	private SocialAccountLookupPort socialAccountLookup;
	@Mock
	private SocialAccountSavePort socialAccountSave;
	@Mock
	private MemberSavePort memberSave;
	@Mock
	private JwtTokenProvider jwtTokenProvider;

	@InjectMocks
	private AuthService authService;

	@Test
	void loginWithKakao_existingActiveMember_returnsAccessAndRefreshTokens() {
		when(socialLogin.verify("code")).thenReturn(new VerifiedSocialProfile(SUBJECT, "nickname", "profile"));
		Member member = Member.createForOnboarding("profile", "nickname", SystemRole.USER);
		ReflectionTestUtils.setField(member, "id", 1L);
		member.completeOnboarding(FamilyRole.PARENT);
		when(socialAccountLookup.findByProviderAndSocialAccountId(SUBJECT.provider(), SUBJECT.socialAccountId()))
			.thenReturn(Optional.of(SocialAccount.create(member, SUBJECT.provider(), SUBJECT.socialAccountId())));
		when(jwtTokenProvider.createAccessToken(1L, "PARENT")).thenReturn("access-token");
		when(jwtTokenProvider.createRefreshToken(1L)).thenReturn("refresh-token");

		KakaoLoginResponse response = authService.loginWithKakao("code", "state", "state");

		assertEquals(KakaoLoginResponse.existing("access-token", "refresh-token"), response);
		verifyNoInteractions(memberSave, socialAccountSave);
	}

	@Test
	void loginWithKakao_existingOnboardingMember_returnsOnboardingTokenOnly() {
		when(socialLogin.verify("code")).thenReturn(new VerifiedSocialProfile(SUBJECT, "nickname", "profile"));
		Member member = Member.createForOnboarding("profile", "nickname", SystemRole.USER);
		when(socialAccountLookup.findByProviderAndSocialAccountId(SUBJECT.provider(), SUBJECT.socialAccountId()))
			.thenReturn(Optional.of(SocialAccount.create(member, SUBJECT.provider(), SUBJECT.socialAccountId())));
		when(jwtTokenProvider.createOnboardingToken("KAKAO:account-123")).thenReturn("onboarding-token");

		KakaoLoginResponse response = authService.loginWithKakao("code", "state", "state");

		assertEquals(KakaoLoginResponse.onboarding("onboarding-token"), response);
		verifyNoInteractions(memberSave, socialAccountSave);
	}

	@Test
	void loginWithKakao_newMember_persistsSkeletonMemberAndReturnsOnboardingToken() {
		when(socialLogin.verify("code")).thenReturn(new VerifiedSocialProfile(SUBJECT, "nickname", "profile"));
		when(memberSave.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(jwtTokenProvider.createOnboardingToken("KAKAO:account-123")).thenReturn("onboarding-token");

		KakaoLoginResponse response = authService.loginWithKakao("code", "state", "state");

		assertEquals(KakaoLoginResponse.onboarding("onboarding-token"), response);
		ArgumentCaptor<Member> memberCaptor = ArgumentCaptor.forClass(Member.class);
		ArgumentCaptor<SocialAccount> accountCaptor = ArgumentCaptor.forClass(SocialAccount.class);
		var order = inOrder(memberSave, socialAccountSave);
		order.verify(memberSave).save(memberCaptor.capture());
		order.verify(socialAccountSave).save(accountCaptor.capture());

		Member member = memberCaptor.getValue();
		assertEquals(MemberStatus.ONBOARDING, member.getStatus());
		assertEquals(SystemRole.USER, member.getSystemRole());
		assertEquals("nickname", member.getNickname());
		assertEquals("profile", member.getProfileImageUrl());
		assertSame(member, accountCaptor.getValue().getMember());
		assertEquals(SUBJECT.provider(), accountCaptor.getValue().getProvider());
		assertEquals(SUBJECT.socialAccountId(), accountCaptor.getValue().getSocialAccountId());
	}

	@Test
	void loginWithKakao_invalidStateStopsBeforeKakaoOrPersistence() {
		BaseException ex = assertThrows(BaseException.class,
			() -> authService.loginWithKakao("code", "actual", "expected"));

		assertEquals(GlobalErrorCode.INVALID_OAUTH_STATE.getCode(), ex.getCode());
		verifyNoInteractions(socialLogin, socialAccountLookup, socialAccountSave, memberSave, jwtTokenProvider);
	}
}
