package com.ssafy.nanum.wallet.dto;

public record ChargeReadyResponse(
	Long chargeId,
	Long amount,
	String orderId,
	String orderName,
	String pgProvider,
	String clientKey,
	String customerKey
) {
}
