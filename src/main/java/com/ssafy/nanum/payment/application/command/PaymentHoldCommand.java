package com.ssafy.nanum.payment.application.command;

public record PaymentHoldCommand(
	Long bidId,
	Long auctionId,
	Long payerId,
	Long payeeId,
	Long amount,
	String pgProvider,
	String pgPaymentKey,
	String pgOrderId
) {
}
