package com.ssafy.nanum.payment.pg;

import com.ssafy.nanum.payment.application.command.PaymentApproveCommand;
import java.util.Optional;

public interface PgClient {

	PgApprove approve(PaymentApproveCommand command);

	PgRefund refund(PaymentRefundCommand command);

	default Optional<PgPayment> findByOrderId(String orderId) {
		return Optional.empty();
	}
}
