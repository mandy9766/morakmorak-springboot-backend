package com.ssafy.nanum.chat.dto;

import java.math.BigDecimal;

public record ChatLocationRequest(
	String name,
	String address,
	BigDecimal latitude,
	BigDecimal longitude,
	String provider,
	String placeId
) {
}
