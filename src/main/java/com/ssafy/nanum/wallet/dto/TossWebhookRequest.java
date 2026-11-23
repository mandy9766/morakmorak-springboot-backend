package com.ssafy.nanum.wallet.dto;

import org.springframework.util.StringUtils;

public record TossWebhookRequest(
	String eventType,
	WebhookPayment data
) {

	public String orderId() {
		return data == null ? null : data.orderId();
	}

	public boolean hasOrderId() {
		return StringUtils.hasText(orderId());
	}

	public record WebhookPayment(
		String paymentKey,
		String orderId,
		String status,
		Long totalAmount
	) {
	}
}
