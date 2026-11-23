package com.ssafy.nanum.wallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ChargeConfirmRequest(
	@NotBlank @Size(max = 255) String paymentKey,
	@NotBlank @Size(max = 255) String orderId,
	@NotNull @Positive Long amount
) {
}
