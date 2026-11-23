package com.ssafy.nanum.payment.infrastructure;

import com.ssafy.nanum.payment.domain.Payment;
import com.ssafy.nanum.payment.domain.PaymentRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepositoryImpl implements PaymentRepository {

	private final PaymentMapper paymentMapper;

	public PaymentRepositoryImpl(PaymentMapper paymentMapper) {
		this.paymentMapper = paymentMapper;
	}

	@Override
	public void save(Payment payment) {
		if (payment.isNew()) {
			paymentMapper.insert(payment);
			return;
		}
		// 상태 전이는 도메인이 강제하고, SQL 의 status='HELD' 가드는 2차 방어로 유지한다
		switch (payment.getStatus()) {
			case SETTLED -> paymentMapper.markSettled(payment.getPaymentId());
			case REFUNDED -> paymentMapper.markRefunded(payment.getPaymentId(), payment.getRefundReason());
			case HELD -> {
			}
		}
	}

	@Override
	public Optional<Payment> findHeldByBidId(Long bidId) {
		return paymentMapper.findHeldByBidId(bidId);
	}

	@Override
	public Optional<Payment> findHeldByTradeId(Long tradeId) {
		return paymentMapper.findHeldByTradeId(tradeId);
	}

	@Override
	public Optional<Payment> findHeldByTradeIdForUpdate(Long tradeId) {
		return paymentMapper.findHeldByTradeIdForUpdate(tradeId);
	}

	@Override
	public Optional<Payment> findByTradeId(Long tradeId) {
		return paymentMapper.findByTradeId(tradeId);
	}

	@Override
	public void linkTrade(Long bidId, Long tradeId) {
		paymentMapper.linkTrade(bidId, tradeId);
	}

	@Override
	public List<Payment> listHeldWithFinishedBid() {
		return paymentMapper.listHeldWithFinishedBid();
	}

	@Override
	public List<Payment> listHeldWithCanceledTrade() {
		return paymentMapper.listHeldWithCanceledTrade();
	}
}
