package com.oneco.backend.auth.application.port.in;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;

public interface LoginBridgeUseCase {

	String save(KakaoLoginResponse response);

	KakaoLoginResponse consume(String key);
}
