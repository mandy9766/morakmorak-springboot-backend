package com.ssafy.nanum.payment.application.dto;

public record PaymentReadyInfo(
	Long amount,
	String orderId,
	String orderName,
	String pgProvider
) {
}
