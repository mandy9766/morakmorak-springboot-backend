package com.ssafy.nanum.wallet.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChargeReadyRequest(
	@NotNull @Positive Long amount
) {
}
