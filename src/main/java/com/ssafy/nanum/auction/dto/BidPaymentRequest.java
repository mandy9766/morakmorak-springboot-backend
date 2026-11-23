package com.ssafy.nanum.auction.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BidPaymentRequest(
	@NotNull @Positive Long bidPrice
) {
}
