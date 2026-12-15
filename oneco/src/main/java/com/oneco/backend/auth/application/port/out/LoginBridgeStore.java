package com.oneco.backend.auth.application.port.out;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;

public interface LoginBridgeStore {

	String save(KakaoLoginResponse response);

	/** Removes and returns the result once, or returns null when it is absent or expired. */
	KakaoLoginResponse consume(String key);
}
