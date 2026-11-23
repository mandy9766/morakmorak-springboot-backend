package com.ssafy.nanum.payment.pg;

public record PaymentRefundCommand(
	String paymentKey,
	String reason
) {
}
