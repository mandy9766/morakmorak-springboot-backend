package com.ssafy.nanum.chat.dto;

import com.ssafy.nanum.chat.domain.MessageLocation;
import java.math.BigDecimal;

public record ChatLocationResponse(
	String name,
	String address,
	BigDecimal latitude,
	BigDecimal longitude,
	String provider,
	String placeId
) {

	public static ChatLocationResponse from(MessageLocation location) {
		if (location == null) {
			return null;
		}
		return new ChatLocationResponse(
			location.getName(),
			location.getAddress(),
			location.getLatitude(),
			location.getLongitude(),
			location.getProvider(),
			location.getPlaceId()
		);
	}
}
