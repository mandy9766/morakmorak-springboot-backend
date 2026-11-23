package com.ssafy.nanum.payment.pg;

import com.ssafy.nanum.payment.application.command.PaymentApproveCommand;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.pg.provider", havingValue = "mock", matchIfMissing = true)
public class MockPgClient implements PgClient {

	private final ConcurrentMap<String, PgPayment> payments = new ConcurrentHashMap<>();

	@Override
	public PgApprove approve(PaymentApproveCommand command) {
		boolean approved = !"FAIL".equalsIgnoreCase(command.paymentKey());
		if (approved) {
			payments.put(command.orderId(), new PgPayment("MOCK", command.paymentKey(), command.orderId(), command.amount(), "DONE"));
		}
		return new PgApprove(approved, "MOCK", command.paymentKey(), command.orderId(), command.amount());
	}

	@Override
	public PgRefund refund(PaymentRefundCommand command) {
		return new PgRefund(true, "refund-" + command.paymentKey());
	}

	@Override
	public Optional<PgPayment> findByOrderId(String orderId) {
		return Optional.ofNullable(payments.get(orderId));
	}
}
