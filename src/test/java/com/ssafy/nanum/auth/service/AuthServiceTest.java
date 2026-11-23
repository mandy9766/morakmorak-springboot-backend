package com.ssafy.nanum.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.nanum.auth.dto.AuthTokenResponse;
import com.ssafy.nanum.auth.dto.MemberSummaryResponse;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

	private MemberService memberService;
	private PasswordEncoder passwordEncoder;
	private JwtProvider jwtProvider;
	private AuthService authService;

	@BeforeEach
	void setUp() {
		memberService = Mockito.mock(MemberService.class);
		passwordEncoder = Mockito.mock(PasswordEncoder.class);
		jwtProvider = Mockito.mock(JwtProvider.class);
		authService = new AuthService(memberService, passwordEncoder, jwtProvider);
	}

	@Test
	void signupEncodesPasswordAndCreatesMember() {
		Member member = member(Member.Status.ACTIVE);
		when(passwordEncoder.encode("password123")).thenReturn("encoded");
		when(memberService.create("user@example.com", "encoded", "user")).thenReturn(member);

		MemberSummaryResponse response = authService.signup("user@example.com", "password123", "user");

		assertThat(response.memberId()).isEqualTo(1L);
		assertThat(response.email()).isEqualTo("user@example.com");
		verify(passwordEncoder).encode("password123");
		verify(memberService).create("user@example.com", "encoded", "user");
	}

	@Test
	void loginDelegatesAuthenticationAndReturnsTokens() {
		Member member = member(Member.Status.ACTIVE);
		when(memberService.authenticate("user@example.com", "password123")).thenReturn(member);
		when(jwtProvider.createAccessToken(any(UserPrincipal.class))).thenReturn("access");
		when(jwtProvider.createRefreshToken(any(UserPrincipal.class))).thenReturn("refresh");

		AuthTokenResponse response = authService.login("user@example.com", "password123");

		assertThat(response.accessToken()).isEqualTo("access");
		assertThat(response.refreshToken()).isEqualTo("refresh");
		assertThat(response.user().memberId()).isEqualTo(1L);
		verify(memberService).authenticate("user@example.com", "password123");
	}

	@Test
	void refreshRejectsNonRefreshToken() {
		when(jwtProvider.isRefreshToken("access-token")).thenReturn(false);

		assertThatThrownBy(() -> authService.refresh("access-token"))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.UNAUTHORIZED);

		verify(jwtProvider, never()).parse("access-token");
		verify(memberService, never()).getActiveById(any());
	}

	@Test
	void refreshRejectsInactiveMember() {
		when(jwtProvider.isRefreshToken("refresh")).thenReturn(true);
		when(jwtProvider.parse("refresh")).thenReturn(new UserPrincipal(1L, "user@example.com", "USER", "ACTIVE"));
		when(memberService.getActiveById(1L)).thenThrow(new BusinessException(ErrorCode.MEMBER_NOT_ACTIVE));

		assertThatThrownBy(() -> authService.refresh("refresh"))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.MEMBER_NOT_ACTIVE);
	}

	@Test
	void refreshReissuesTokens() {
		Member member = member(Member.Status.ACTIVE);
		when(jwtProvider.isRefreshToken("refresh")).thenReturn(true);
		when(jwtProvider.parse("refresh")).thenReturn(new UserPrincipal(1L, "user@example.com", "USER", "ACTIVE"));
		when(memberService.getActiveById(1L)).thenReturn(member);
		when(jwtProvider.createAccessToken(any(UserPrincipal.class))).thenReturn("new-access");
		when(jwtProvider.createRefreshToken(any(UserPrincipal.class))).thenReturn("new-refresh");

		AuthTokenResponse response = authService.refresh("refresh");

		assertThat(response.accessToken()).isEqualTo("new-access");
		assertThat(response.refreshToken()).isEqualTo("new-refresh");
		assertThat(response.user().memberId()).isEqualTo(1L);
		verify(memberService).getActiveById(1L);
	}

	private Member member(Member.Status status) {
		Member member = Member.createUser("user@example.com", "encoded", "user");
		member.setMemberId(1L);
		member.setStatus(status);
		return member;
	}
}
