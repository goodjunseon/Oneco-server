package com.oneco.backend.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.oneco.backend.auth.application.OnboardingService;
import com.oneco.backend.auth.application.dto.OnboardingRequest;
import com.oneco.backend.auth.application.dto.TokensResponse;
import com.oneco.backend.auth.application.port.in.OnboardingUseCase;
import com.oneco.backend.auth.application.port.out.SocialAccountLookupPort;
import com.oneco.backend.auth.application.port.out.SocialAccountSavePort;
import com.oneco.backend.auth.domain.oauth.SocialAccount;
import com.oneco.backend.auth.domain.oauth.SocialProvider;
import com.oneco.backend.auth.infrastructure.persistence.SocialAccountPersistenceAdapter;
import com.oneco.backend.global.config.JpaConfig;
import com.oneco.backend.global.security.jwt.JwtTokenProvider;
import com.oneco.backend.member.application.port.out.MemberPersistencePort;
import com.oneco.backend.member.application.port.out.MemberSavePort;
import com.oneco.backend.member.domain.FamilyRole;
import com.oneco.backend.member.domain.Member;
import com.oneco.backend.member.domain.MemberStatus;
import com.oneco.backend.member.domain.SystemRole;
import com.oneco.backend.member.infrastructure.persistence.MemberPersistenceAdapter;

import io.jsonwebtoken.Jwts;

@DataJpaTest
@ActiveProfiles("test")
@Import({JpaConfig.class, MemberPersistenceAdapter.class, SocialAccountPersistenceAdapter.class, OnboardingService.class})
class SocialAccountPersistenceTest {

	@Autowired
	private MemberSavePort memberSave;
	@Autowired
	private MemberPersistencePort memberLookup;
	@Autowired
	private SocialAccountSavePort accountSave;
	@Autowired
	private SocialAccountLookupPort accountLookup;
	@Autowired
	private OnboardingUseCase onboarding;
	@Autowired
	private TestEntityManager entityManager;
	@MockitoBean
	private JwtTokenProvider tokens;

	@Test
	void completesOnboardingThroughThePersistedSocialAccountOwner() {
		Member member = memberSave.save(Member.createForOnboarding("profile", "nick", SystemRole.USER));
		Long memberId = member.getId();
		accountSave.save(SocialAccount.create(member, SocialProvider.KAKAO, "account-id"));
		entityManager.flush();
		entityManager.clear();
		when(tokens.createAccessToken(memberId, "PARENT")).thenReturn("access");
		when(tokens.createRefreshToken(memberId)).thenReturn("refresh");

		TokensResponse response = onboarding.complete(Jwts.claims().subject("KAKAO:account-id").build(),
			new OnboardingRequest(FamilyRole.PARENT));
		entityManager.flush();
		entityManager.clear();

		assertEquals(new TokensResponse("access", "refresh"), response);
		Member saved = memberLookup.findById(memberId).orElseThrow();
		assertEquals(MemberStatus.ACTIVE, saved.getStatus());
		assertEquals(FamilyRole.PARENT, saved.getFamilyRole());
		SocialAccount account = accountLookup.findByProviderAndSocialAccountId(SocialProvider.KAKAO, "account-id")
			.orElseThrow();
		assertEquals(memberId, account.getMember().getId());
	}
}
