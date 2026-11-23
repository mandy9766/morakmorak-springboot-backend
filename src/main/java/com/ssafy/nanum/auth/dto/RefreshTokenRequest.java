package com.ssafy.nanum.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(
	@NotBlank
	String refreshToken
) {
}
