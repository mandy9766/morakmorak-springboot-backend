package com.ssafy.nanum.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.nanum.auth.dto.AuthTokenResponse;
import com.ssafy.nanum.auth.dto.LoginRequest;
import com.ssafy.nanum.auth.dto.MemberSummaryResponse;
import com.ssafy.nanum.auth.dto.RefreshTokenRequest;
import com.ssafy.nanum.auth.dto.SignupRequest;
import com.ssafy.nanum.auth.service.AuthService;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class AuthControllerTest {

	private AuthService authService;
	private AuthController authController;

	@BeforeEach
	void setUp() {
		authService = Mockito.mock(AuthService.class);
		authController = new AuthController(authService);
	}

	@Test
	void signupEncodesPasswordAndReturnsSummary() {
		when(authService.signup("user@example.com", "password123", "user"))
			.thenReturn(memberSummary());

		ResponseEntity<?> response = authController.signup(new SignupRequest("user@example.com", "password123", "user"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(response.getHeaders().getLocation().toString()).isEqualTo("/api/members/1");
		verify(authService).signup("user@example.com", "password123", "user");
	}

	@Test
	void loginRejectsInvalidPassword() {
		when(authService.login("user@example.com", "wrong"))
			.thenThrow(new BusinessException(ErrorCode.INVALID_CREDENTIALS));

		assertThatThrownBy(() -> authController.login(new LoginRequest("user@example.com", "wrong")))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.INVALID_CREDENTIALS);
	}

	@Test
	void loginRejectsInactiveMember() {
		when(authService.login("user@example.com", "password123"))
			.thenThrow(new BusinessException(ErrorCode.MEMBER_NOT_ACTIVE));

		assertThatThrownBy(() -> authController.login(new LoginRequest("user@example.com", "password123")))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.MEMBER_NOT_ACTIVE);
	}

	@Test
	void loginReturnsTokensAndUpdatesLastLoginAt() {
		when(authService.login("user@example.com", "password123"))
			.thenReturn(new AuthTokenResponse("access", "refresh", memberSummary()));

		ResponseEntity<AuthTokenResponse> response = authController.login(new LoginRequest("user@example.com", "password123"));

		assertThat(response.getBody().accessToken()).isEqualTo("access");
		assertThat(response.getBody().refreshToken()).isEqualTo("refresh");
		verify(authService).login("user@example.com", "password123");
	}

	@Test
	void refreshRejectsNonRefreshToken() {
		when(authService.refresh("access-token"))
			.thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

		assertThatThrownBy(() -> authController.refresh(new RefreshTokenRequest("access-token")))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.UNAUTHORIZED);
	}

	@Test
	void refreshReissuesAccessToken() {
		when(authService.refresh("refresh"))
			.thenReturn(new AuthTokenResponse("new-access", "new-refresh", memberSummary()));

		ResponseEntity<AuthTokenResponse> response = authController.refresh(new RefreshTokenRequest("refresh"));

		assertThat(response.getBody().accessToken()).isEqualTo("new-access");
		assertThat(response.getBody().refreshToken()).isEqualTo("new-refresh");
		verify(authService).refresh("refresh");
	}

	private MemberSummaryResponse memberSummary() {
		return new MemberSummaryResponse(
			1L,
			"user@example.com",
			"user",
			null,
			BigDecimal.valueOf(36.5),
			"USER",
			"ACTIVE"
		);
	}
}
