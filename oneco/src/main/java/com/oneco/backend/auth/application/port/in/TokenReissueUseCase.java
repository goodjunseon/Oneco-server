package com.oneco.backend.auth.application.port.in;

import com.oneco.backend.auth.application.dto.TokenReissueResponse;

import io.jsonwebtoken.Claims;

public interface TokenReissueUseCase {

	TokenReissueResponse reissue(Claims refreshClaims);
}
