package com.oneco.backend.auth.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.oneco.backend.auth.application.port.out.SocialAccountLookupPort;
import com.oneco.backend.auth.application.port.out.SocialAccountSavePort;
import com.oneco.backend.auth.domain.oauth.SocialAccount;
import com.oneco.backend.auth.domain.oauth.SocialProvider;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SocialAccountPersistenceAdapter implements SocialAccountLookupPort, SocialAccountSavePort {

	private final SocialAccountJpaRepository repository;

	@Override
	public Optional<SocialAccount> findByProviderAndSocialAccountId(SocialProvider provider, String socialAccountId) {
		return repository.findByProviderAndSocialAccountId(provider, socialAccountId);
	}

	@Override
	public void save(SocialAccount account) {
		repository.save(account);
	}
}
