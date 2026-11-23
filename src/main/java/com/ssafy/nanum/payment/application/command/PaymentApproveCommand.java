package com.ssafy.nanum.payment.application.command;

public record PaymentApproveCommand(
	Long auctionId,
	Long payerId,
	Long bidPrice,
	Long amount,
	String paymentKey,
	String orderId,
	String idempotencyKey
) {

	public PaymentApproveCommand(
		Long auctionId,
		Long payerId,
		Long bidPrice,
		Long amount,
		String paymentKey,
		String orderId
	) {
		this(auctionId, payerId, bidPrice, amount, paymentKey, orderId, null);
	}
}
