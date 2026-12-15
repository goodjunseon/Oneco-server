package com.oneco.backend.auth.application.port.in;

import com.oneco.backend.auth.application.dto.OnboardingRequest;
import com.oneco.backend.auth.application.dto.TokensResponse;

import io.jsonwebtoken.Claims;

public interface OnboardingUseCase {

	TokensResponse complete(Claims claims, OnboardingRequest request);
}
