package com.ssafy.nanum.auth.controller;

import com.ssafy.nanum.auth.dto.AuthTokenResponse;
import com.ssafy.nanum.auth.dto.LoginRequest;
import com.ssafy.nanum.auth.dto.LogoutResponse;
import com.ssafy.nanum.auth.dto.MemberSummaryResponse;
import com.ssafy.nanum.auth.dto.RefreshTokenRequest;
import com.ssafy.nanum.auth.dto.SignupRequest;
import com.ssafy.nanum.auth.service.AuthService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/auth/signup")
	public ResponseEntity<MemberSummaryResponse> signup(@Valid @RequestBody SignupRequest request) {
		MemberSummaryResponse response = authService.signup(request.email(), request.password(), request.nickname());

		return ResponseEntity
			.created(URI.create("/api/members/" + response.memberId()))
			.body(response);
	}

	@PostMapping("/auth/login")
	public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
		return ResponseEntity.ok(authService.login(request.email(), request.password()));
	}

	@PostMapping("/auth/logout")
	public ResponseEntity<LogoutResponse> logout() {
		return ResponseEntity.ok(new LogoutResponse("로그아웃되었습니다."));
	}

	@PostMapping("/auth/refresh")
	public ResponseEntity<AuthTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
		return ResponseEntity.ok(authService.refresh(request.refreshToken()));
	}
}
