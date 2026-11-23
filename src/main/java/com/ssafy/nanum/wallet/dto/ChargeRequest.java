package com.ssafy.nanum.wallet.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ChargeRequest(
	@NotNull @Positive Long amount,
	@Size(max = 100) String pgPaymentKey
) {
}
