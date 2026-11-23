package com.ssafy.nanum.trade.dto;

import com.ssafy.nanum.trade.domain.Cancellation;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TradeCancelRequest(
	@NotNull Cancellation.Reason reason,
	@Size(max = 500) String detail
) {

	public Cancellation toCancellation() {
		return new Cancellation(reason, detail);
	}
}
