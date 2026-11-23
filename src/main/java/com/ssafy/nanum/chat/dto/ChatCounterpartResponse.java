package com.ssafy.nanum.chat.dto;

import java.math.BigDecimal;

public record ChatCounterpartResponse(
	Long memberId,
	String nickname,
	String profileImageUrl,
	BigDecimal temperature
) {
}
