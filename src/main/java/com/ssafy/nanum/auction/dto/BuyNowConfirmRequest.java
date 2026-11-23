package com.ssafy.nanum.auction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BuyNowConfirmRequest(
	@NotNull @Positive Long amount,
	@NotBlank String paymentKey,
	@NotBlank String orderId
) {
}
