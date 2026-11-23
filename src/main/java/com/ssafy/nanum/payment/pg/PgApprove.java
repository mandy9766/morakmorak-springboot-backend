package com.ssafy.nanum.payment.pg;

public record PgApprove(
	boolean approved,
	boolean unknown,
	String pgProvider,
	String paymentKey,
	String orderId,
	Long amount
) {

	public PgApprove(boolean approved, String pgProvider, String paymentKey, String orderId, Long amount) {
		this(approved, false, pgProvider, paymentKey, orderId, amount);
	}

	public static PgApprove unknown(String pgProvider, String paymentKey, String orderId, Long amount) {
		return new PgApprove(false, true, pgProvider, paymentKey, orderId, amount);
	}
}
