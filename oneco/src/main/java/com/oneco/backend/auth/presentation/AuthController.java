package com.oneco.backend.auth.presentation;

import static com.oneco.backend.global.security.jwt.filter.RefreshTokenFilter.*;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import com.oneco.backend.auth.application.dto.KakaoLoginResponse;
import com.oneco.backend.auth.application.dto.TokenReissueResponse;
import com.oneco.backend.auth.application.port.in.KakaoLoginUseCase;
import com.oneco.backend.auth.application.port.in.LoginBridgeUseCase;
import com.oneco.backend.auth.application.port.in.TokenReissueUseCase;
import com.oneco.backend.global.config.FrontendProperties;
import com.oneco.backend.global.response.DataResponse;

import io.jsonwebtoken.Claims;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "인증 관련 API")
public class AuthController {

	private static final String KAKAO_OAUTH_STATE_SESSION_KEY = "KAKAO_OAUTH_STATE";

	private final KakaoLoginUseCase kakaoLogin;
	private final TokenReissueUseCase tokenReissue;
	private final FrontendProperties frontendProperties;
	private final LoginBridgeUseCase loginBridge;

	@Operation(
		summary = "카카오 로그인 시작(Authorize로 리다이렉트)",
		description = """
			카카오 OAuth 인가 페이지로 302 리다이렉트한다.
			서버에서 state를 생성해 세션(또는 Redis)에 저장한 뒤 authorize URL에 포함한다.
			"""
	)
	@ApiResponses({
		@ApiResponse(responseCode = "302", description = "카카오 인가 페이지로 리다이렉트"),
		@ApiResponse(responseCode = "500", description = "서버 오류", content = @Content)
	})
	@GetMapping("/kakao/login")
	public ResponseEntity<Void> redirectTokKakao(@Parameter(hidden = true) HttpSession session) {
		String state = UUID.randomUUID().toString();
		session.setAttribute(KAKAO_OAUTH_STATE_SESSION_KEY, state);
		return ResponseEntity.status(HttpStatus.FOUND)
			.location(kakaoLogin.authorizationUri(state))
			.build();
	}

	@Operation(summary = "카카오 로그인 콜백")
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "로그인 처리 결과 반환"),
		@ApiResponse(responseCode = "400", description = "state 불일치/요청 오류", content = @Content)
	})
	@GetMapping("/kakao/callback")
	public ResponseEntity<Void> kakaoCallback(
		@Parameter(description = "카카오 인가 코드", required = true)
		@RequestParam("code") String code,
		@Parameter(description = "CSRF 방지용 state", required = true)
		@RequestParam("state") String state,
		@Parameter(hidden = true) HttpSession session
	) {
		String expectedState = (String)session.getAttribute(KAKAO_OAUTH_STATE_SESSION_KEY);
		session.removeAttribute(KAKAO_OAUTH_STATE_SESSION_KEY);

		KakaoLoginResponse response = kakaoLogin.loginWithKakao(code, state, expectedState);
		String key = loginBridge.save(response);
		URI redirect = UriComponentsBuilder.fromUriString(frontendProperties.getBaseUrl())
			.path("/login-bridge")
			.queryParam("key", key)
			.build()
			.toUri();

		return ResponseEntity.status(HttpStatus.FOUND)
			.location(redirect)
			.build();
	}

	/**
	 * 3) 브릿지 결과 조회
	 * - 프론트가 key로 로그인 결과를 1회성으로 가져감
	 */
	@Operation(
		summary = "카카오 로그인 결과 조회 (Bridge Key 소비)",
		description = """
			프론트엔드 브릿지 페이지에서 전달받은 임시 Key를 사용하여 실제 로그인 결과(Access/Refresh Token, 유저 정보)를 조회한다.
			이 Key는 단 한 번만 조회 가능하며, 조회 즉시 저장소에서 삭제(Consume)된다.
			"""
	)
	@ApiResponses({
		@ApiResponse(responseCode = "200", description = "로그인 결과 조회 성공"),
		@ApiResponse(responseCode = "400", description = "유효하지 않거나 만료된 Key", content = @Content)
	})
	@GetMapping("/login-result")
	public DataResponse<KakaoLoginResponse> loginResult(
		@Parameter(description = "리다이렉트 URL로 전달받은 1회용 임시 Key", required = true)
		@RequestParam("key") String key
	) {
		return DataResponse.from(loginBridge.consume(key));
	}

	@Operation(
		summary = "Access 토큰 재발급",
		description = "Refresh 토큰을 검증해 Access(및 필요 시 Refresh) 토큰을 재발급한다."
	)
	@SecurityRequirement(name = "RefreshToken")
	@PostMapping("/refresh")
	public DataResponse<TokenReissueResponse> refresh(
		@Parameter(hidden = true)
		@RequestAttribute(ATTR_REFRESH_CLAIMS) Claims refreshClaims
	) {
		return DataResponse.from(tokenReissue.reissue(refreshClaims));
	}
}
