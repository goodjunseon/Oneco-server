package com.oneco.backend.auth.application.port.out;

import com.oneco.backend.auth.domain.oauth.SocialAccount;

public interface SocialAccountSavePort {

	void save(SocialAccount account);
}
