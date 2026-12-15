package com.oneco.backend.auth.application.port.out;

import java.util.Optional;

import com.oneco.backend.auth.domain.oauth.SocialAccount;
import com.oneco.backend.auth.domain.oauth.SocialProvider;

public interface SocialAccountLookupPort {

	Optional<SocialAccount> findByProviderAndSocialAccountId(SocialProvider provider, String socialAccountId);
}
