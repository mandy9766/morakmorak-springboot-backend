package com.ssafy.nanum.payment.pg;

public record PgPayment(
	String pgProvider,
	String paymentKey,
	String orderId,
	Long amount,
	String status
) {

	public boolean isDone() {
		return "DONE".equals(status);
	}

	public boolean isFailedOrExpired() {
		return "ABORTED".equals(status) || "EXPIRED".equals(status) || "CANCELED".equals(status);
	}
}
