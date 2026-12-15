package com.oneco.backend.auth.application.port.in;

import java.net.URI;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;

public interface KakaoLoginUseCase {

	URI authorizationUri(String state);

	KakaoLoginResponse loginWithKakao(String code, String state, String expectedState);
}
