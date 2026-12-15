package com.oneco.backend.auth.application;

import org.springframework.stereotype.Service;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;
import com.oneco.backend.auth.application.port.in.LoginBridgeUseCase;
import com.oneco.backend.auth.application.port.out.LoginBridgeStore;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.constant.GlobalErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LoginBridgeService implements LoginBridgeUseCase {

	private final LoginBridgeStore store;

	@Override
	public String save(KakaoLoginResponse response) {
		return store.save(response);
	}

	@Override
	public KakaoLoginResponse consume(String key) {
		KakaoLoginResponse response = store.consume(key);
		if (response == null) {
			throw BaseException.from(GlobalErrorCode.INVALID_REQUEST);
		}
		return response;
	}
}
