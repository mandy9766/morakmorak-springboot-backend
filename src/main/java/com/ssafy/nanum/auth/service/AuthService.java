package com.ssafy.nanum.auth.service;

import com.ssafy.nanum.auth.dto.AuthTokenResponse;
import com.ssafy.nanum.auth.dto.MemberSummaryResponse;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;

	public AuthService(MemberService memberService, PasswordEncoder passwordEncoder, JwtProvider jwtProvider) {
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
	}

	public MemberSummaryResponse signup(String email, String rawPassword, String nickname) {
		String encodedPassword = passwordEncoder.encode(rawPassword);
		Member member = memberService.create(email, encodedPassword, nickname);
		return MemberSummaryResponse.from(member);
	}

	public AuthTokenResponse login(String email, String rawPassword) {
		Member member = memberService.authenticate(email, rawPassword);
		return createTokenResponse(member);
	}

	public AuthTokenResponse refresh(String refreshToken) {
		if (!jwtProvider.isRefreshToken(refreshToken)) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}

		UserPrincipal principal = jwtProvider.parse(refreshToken);
		Member member = memberService.getActiveById(principal.memberId());
		return createTokenResponse(member);
	}

	private AuthTokenResponse createTokenResponse(Member member) {
		UserPrincipal principal = toPrincipal(member);
		return new AuthTokenResponse(
			jwtProvider.createAccessToken(principal),
			jwtProvider.createRefreshToken(principal),
			MemberSummaryResponse.from(member)
		);
	}

	private UserPrincipal toPrincipal(Member member) {
		return new UserPrincipal(
			member.getMemberId(),
			member.getEmail(),
			member.getRole().name(),
			member.getStatus().name()
		);
	}
}
