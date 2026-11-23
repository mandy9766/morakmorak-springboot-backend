package com.ssafy.nanum.payment.application.dto;

public record PaymentApproval(
	String pgProvider,
	String paymentKey,
	String orderId,
	Long amount
) {
}
