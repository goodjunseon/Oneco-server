package com.oneco.backend.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.oneco.backend.auth.application.LoginBridgeService;
import com.oneco.backend.auth.application.dto.KakaoLoginResponse;
import com.oneco.backend.auth.application.port.in.KakaoLoginUseCase;
import com.oneco.backend.auth.application.port.in.TokenReissueUseCase;
import com.oneco.backend.auth.application.port.out.LoginBridgeStore;
import com.oneco.backend.auth.infrastructure.oauth.kakao.KakaoLoginAdapter;
import com.oneco.backend.auth.infrastructure.oauth.kakao.client.KakaoOAuthClient;
import com.oneco.backend.auth.infrastructure.oauth.kakao.config.KakaoOAuthProperties;
import com.oneco.backend.auth.presentation.AuthController;
import com.oneco.backend.global.config.FrontendProperties;
import com.oneco.backend.global.exception.BaseException;
import com.oneco.backend.global.exception.GlobalExceptionHandler;
import com.oneco.backend.global.exception.constant.GlobalErrorCode;

class AuthControllerTest {

	private static final String STATE_ATTRIBUTE = "KAKAO_OAUTH_STATE";

	private final KakaoLoginUseCase auth = mock(KakaoLoginUseCase.class);
	private final LoginBridgeStore bridge = mock(LoginBridgeStore.class);
	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		KakaoOAuthProperties kakao = new KakaoOAuthProperties();
		kakao.setBaseUrl("https://kakao.example");
		kakao.setClientId("client");
		kakao.setRedirectUri("https://api.example/api/auth/kakao/callback");
		FrontendProperties frontend = new FrontendProperties();
		frontend.setBaseUrl("https://oneco.example");
		KakaoLoginAdapter adapter = new KakaoLoginAdapter(kakao, mock(KakaoOAuthClient.class), mock(JwtDecoder.class));
		when(auth.authorizationUri(anyString())).thenAnswer(invocation -> adapter.authorizationUri(invocation.getArgument(0)));
		AuthController controller = new AuthController(auth, mock(TokenReissueUseCase.class),
			frontend, new LoginBridgeService(bridge));
		mvc = MockMvcBuilders.standaloneSetup(controller)
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();
	}

	@Test
	void login_savesStateAndRedirectsToKakao() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String location = mvc.perform(get("/api/auth/kakao/login").session(session))
			.andExpect(status().isFound())
			.andReturn().getResponse().getHeader("Location");

		String state = (String)session.getAttribute(STATE_ATTRIBUTE);
		assertDoesNotThrow(() -> UUID.fromString(state));
		assertEquals("https://kakao.example/oauth/authorize?response_type=code&client_id=client"
			+ "&redirect_uri=https://api.example/api/auth/kakao/callback"
			+ "&scope=openid%20profile_nickname%20profile_image&state=" + state, location);
	}

	@Test
	void callback_consumesSessionStateAndRedirectsWithBridgeKey() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(STATE_ATTRIBUTE, "issued-state");
		KakaoLoginResponse result = KakaoLoginResponse.onboarding("onboarding-token");
		when(auth.loginWithKakao("code", "issued-state", "issued-state")).thenReturn(result);
		when(bridge.save(result)).thenReturn("bridge-key");
		when(auth.loginWithKakao("code", "issued-state", null))
			.thenThrow(BaseException.from(GlobalErrorCode.INVALID_OAUTH_STATE));

		mvc.perform(get("/api/auth/kakao/callback").session(session)
			.param("code", "code").param("state", "issued-state"))
			.andExpect(status().isFound())
			.andExpect(redirectedUrl("https://oneco.example/login-bridge?key=bridge-key"));
		assertNull(session.getAttribute(STATE_ATTRIBUTE));

		mvc.perform(get("/api/auth/kakao/callback").session(session)
			.param("code", "code").param("state", "issued-state"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_OAUTH_STATE.getCode()));
		verify(bridge, times(1)).save(result);
	}

	@Test
	void loginResult_returnsTokensOrInvalidRequest() throws Exception {
		when(bridge.consume("key")).thenReturn(KakaoLoginResponse.existing("access", "refresh")).thenReturn(null);

		mvc.perform(get("/api/auth/login-result").param("key", "key"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.isNew").value(false))
			.andExpect(jsonPath("$.data.accessToken").value("access"))
			.andExpect(jsonPath("$.data.refreshToken").value("refresh"));

		mvc.perform(get("/api/auth/login-result").param("key", "key"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.getCode()));
	}
}
