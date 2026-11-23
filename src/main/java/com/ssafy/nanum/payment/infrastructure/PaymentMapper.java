package com.ssafy.nanum.payment.infrastructure;

import com.ssafy.nanum.payment.domain.Payment;
import com.ssafy.nanum.payment.domain.RefundReason;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface PaymentMapper {

	int insert(Payment payment);

	Optional<Payment> findHeldByBidId(@Param("bidId") Long bidId);

	Optional<Payment> findHeldByTradeId(@Param("tradeId") Long tradeId);

	Optional<Payment> findHeldByTradeIdForUpdate(@Param("tradeId") Long tradeId);

	Optional<Payment> findByTradeId(@Param("tradeId") Long tradeId);

	int markRefunded(@Param("paymentId") Long paymentId, @Param("reason") RefundReason reason);

	int markSettled(@Param("paymentId") Long paymentId);

	int linkTrade(@Param("bidId") Long bidId, @Param("tradeId") Long tradeId);

	List<Payment> listHeldWithFinishedBid();

	List<Payment> listHeldWithCanceledTrade();
}
