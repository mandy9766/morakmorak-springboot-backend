package com.ssafy.nanum.wallet.repository;

import com.ssafy.nanum.wallet.domain.WalletCharge;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WalletChargeMapper {

	void insert(WalletCharge charge);

	Optional<WalletCharge> findByOrderId(@Param("orderId") String orderId);

	Optional<WalletCharge> findByOrderIdForUpdate(@Param("orderId") String orderId);

	int markApprovedIfReady(
		@Param("orderId") String orderId,
		@Param("paymentKey") String paymentKey
	);

	int markConfirmingIfReady(
		@Param("orderId") String orderId,
		@Param("paymentKey") String paymentKey,
		@Param("idempotencyKey") String idempotencyKey
	);

	int markApprovedIfRecoverable(
		@Param("orderId") String orderId,
		@Param("paymentKey") String paymentKey
	);

	int markFailedIfReady(
		@Param("orderId") String orderId,
		@Param("failureCode") String failureCode,
		@Param("failureMessage") String failureMessage
	);

	int markFailedIfRecoverable(
		@Param("orderId") String orderId,
		@Param("failureCode") String failureCode,
		@Param("failureMessage") String failureMessage
	);

	int markUnknownIfRecoverable(
		@Param("orderId") String orderId,
		@Param("failureCode") String failureCode,
		@Param("failureMessage") String failureMessage
	);

	int markExpiredIfRecoverable(@Param("orderId") String orderId);

	int markChecked(@Param("orderId") String orderId);

	List<WalletCharge> listRecoverableBefore(
		@Param("before") LocalDateTime before,
		@Param("limit") int limit
	);
}
