package com.ssafy.nanum.payment.domain;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository {

	void save(Payment payment);

	Optional<Payment> findHeldByBidId(Long bidId);

	Optional<Payment> findHeldByTradeId(Long tradeId);

	Optional<Payment> findHeldByTradeIdForUpdate(Long tradeId);

	Optional<Payment> findByTradeId(Long tradeId);

	void linkTrade(Long bidId, Long tradeId);

	/** 환불 대상인데 아직 HELD 인 결제 — 입찰이 OUTBID/LOST 로 밀려난 건. */
	List<Payment> listHeldWithFinishedBid();

	/** 환불 대상인데 아직 HELD 인 결제 — 거래가 CANCELED 된 건. */
	List<Payment> listHeldWithCanceledTrade();
}
