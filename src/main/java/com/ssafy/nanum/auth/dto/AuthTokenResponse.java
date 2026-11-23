package com.ssafy.nanum.auth.dto;

public record AuthTokenResponse(
	String accessToken,
	String refreshToken,
	MemberSummaryResponse user
) {
}
