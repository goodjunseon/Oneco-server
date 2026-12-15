package com.oneco.backend.auth.application.port.out;

import java.net.URI;

import com.oneco.backend.auth.application.dto.VerifiedSocialProfile;

public interface SocialLoginPort {

	URI authorizationUri(String state);

	VerifiedSocialProfile verify(String authorizationCode);
}
