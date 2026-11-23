package com.ssafy.nanum.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.payment.application.PaymentService;
import com.ssafy.nanum.payment.application.command.PaymentApproveCommand;
import com.ssafy.nanum.payment.application.command.PaymentHoldCommand;
import com.ssafy.nanum.payment.domain.Payment;
import com.ssafy.nanum.payment.domain.PaymentRepository;
import com.ssafy.nanum.payment.domain.RefundReason;
import com.ssafy.nanum.payment.infrastructure.PaymentQueryMapper;
import com.ssafy.nanum.payment.pg.PgApprove;
import com.ssafy.nanum.payment.pg.PgClient;
import com.ssafy.nanum.payment.pg.PgRefund;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class PaymentServiceTest {

	private PaymentRepository paymentRepository;
	private PgClient pgClient;
	private PaymentQueryMapper paymentQueryMapper;
	private PaymentService paymentService;

	@BeforeEach
	void setUp() {
		paymentRepository = Mockito.mock(PaymentRepository.class);
		pgClient = Mockito.mock(PgClient.class);
		paymentQueryMapper = Mockito.mock(PaymentQueryMapper.class);
		paymentService = new PaymentService(paymentRepository, pgClient, paymentQueryMapper);
	}

	@Test
	void approveRejectsAmountMismatchBeforePgCall() {
		assertThatThrownBy(() -> paymentService.approveBidPayment(
			new PaymentApproveCommand(1L, 2L, 5000L, 4900L, "key", "order")))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
		verify(pgClient, never()).approve(any());
	}

	@Test
	void approveFailsWhenPgRejects() {
		when(pgClient.approve(any())).thenReturn(new PgApprove(false, "MOCK", "key", "order", 5000L));

		assertThatThrownBy(() -> paymentService.approveBidPayment(
			new PaymentApproveCommand(1L, 2L, 5000L, 5000L, "key", "order")))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ErrorCode.BID_PAYMENT_FAILED);
	}

	@Test
	void holdRejectsNonPositiveAmount() {
		assertThatThrownBy(() -> paymentService.hold(
			new PaymentHoldCommand(1L, 1L, 2L, 3L, 0L, "MOCK", "key", "order")))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
		verify(paymentRepository, never()).save(any());
	}

	@Test
	void refundMarksRefundedAfterPgSucceeds() {
		Payment payment = heldPayment();
		when(paymentRepository.findHeldByBidId(10L)).thenReturn(Optional.of(payment));
		when(pgClient.refund(any())).thenReturn(new PgRefund(true, "refund-key"));

		paymentService.refund(10L, RefundReason.OUTBID);

		assertThat(payment.getStatus()).isEqualTo(Payment.Status.REFUNDED);
		assertThat(payment.getRefundReason()).isEqualTo(RefundReason.OUTBID);
		verify(paymentRepository).save(payment);
	}

	@Test
	void refundRetriesPgUpToThreeTimesThenFailsWithoutMarking() {
		Payment payment = heldPayment();
		when(paymentRepository.findHeldByBidId(10L)).thenReturn(Optional.of(payment));
		when(pgClient.refund(any())).thenReturn(new PgRefund(false, null));

		assertThatThrownBy(() -> paymentService.refund(10L, RefundReason.OUTBID))
			.isInstanceOf(BusinessException.class);

		verify(pgClient, times(3)).refund(any());
		assertThat(payment.getStatus()).isEqualTo(Payment.Status.HELD);
		verify(paymentRepository, never()).save(any());
	}

	@Test
	void refundSucceedsOnSecondPgAttempt() {
		Payment payment = heldPayment();
		when(paymentRepository.findHeldByBidId(10L)).thenReturn(Optional.of(payment));
		when(pgClient.refund(any()))
			.thenReturn(new PgRefund(false, null))
			.thenReturn(new PgRefund(true, "refund-key"));

		paymentService.refund(10L, RefundReason.OUTBID);

		verify(pgClient, times(2)).refund(any());
		assertThat(payment.getStatus()).isEqualTo(Payment.Status.REFUNDED);
	}

	@Test
	void settleMarksHeldPaymentSettled() {
		Payment payment = heldPayment();
		when(paymentRepository.findHeldByTradeIdForUpdate(20L)).thenReturn(Optional.of(payment));

		paymentService.settle(20L);

		assertThat(payment.getStatus()).isEqualTo(Payment.Status.SETTLED);
		verify(paymentRepository).save(payment);
	}

	@Test
	void settleFailsAsAlreadySettledWhenSettledPaymentExists() {
		Payment settled = heldPayment();
		settled.settle();
		when(paymentRepository.findHeldByTradeIdForUpdate(20L)).thenReturn(Optional.empty());
		when(paymentRepository.findByTradeId(20L)).thenReturn(Optional.of(settled));

		assertThatThrownBy(() -> paymentService.settle(20L))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ErrorCode.PAYMENT_ALREADY_SETTLED);
	}

	@Test
	void settleFailsAsNotFoundWhenNoPaymentExists() {
		when(paymentRepository.findHeldByTradeIdForUpdate(20L)).thenReturn(Optional.empty());
		when(paymentRepository.findByTradeId(20L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> paymentService.settle(20L))
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ErrorCode.PAYMENT_NOT_FOUND);
	}

	@Test
	void domainRejectsSettleWhenNotHeld() {
		Payment payment = heldPayment();
		payment.refund(RefundReason.OUTBID);

		assertThatThrownBy(payment::settle)
			.isInstanceOf(BusinessException.class)
			.extracting(e -> ((BusinessException) e).getErrorCode())
			.isEqualTo(ErrorCode.PAYMENT_INVALID_STATE);
	}

	@Test
	void retryPendingRefundsRecoversBothTargetsAndIsolatesFailures() {
		Payment outbid = heldPayment();
		Payment canceled = heldPayment();
		when(paymentRepository.listHeldWithFinishedBid()).thenReturn(List.of(outbid));
		when(paymentRepository.listHeldWithCanceledTrade()).thenReturn(List.of(canceled));
		when(pgClient.refund(any())).thenReturn(new PgRefund(true, "refund-key"));

		int refunded = paymentService.retryPendingRefunds();

		assertThat(refunded).isEqualTo(2);
		assertThat(outbid.getRefundReason()).isEqualTo(RefundReason.OUTBID);
		assertThat(canceled.getRefundReason()).isEqualTo(RefundReason.TRADE_CANCELED);
	}

	private Payment heldPayment() {
		Payment payment = Payment.held(10L, 1L, 2L, 3L, 5000L, "MOCK", "pay-key", "order-1");
		payment.setPaymentId(99L);
		return payment;
	}
}
