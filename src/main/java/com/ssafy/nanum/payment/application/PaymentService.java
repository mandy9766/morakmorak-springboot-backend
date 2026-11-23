package com.ssafy.nanum.payment.application;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.payment.application.command.PaymentApproveCommand;
import com.ssafy.nanum.payment.application.command.PaymentHoldCommand;
import com.ssafy.nanum.payment.application.dto.PaymentApproval;
import com.ssafy.nanum.payment.application.dto.PaymentReadyInfo;
import com.ssafy.nanum.payment.application.dto.MyPaymentResponse;
import com.ssafy.nanum.payment.domain.Payment;
import com.ssafy.nanum.payment.domain.PaymentRepository;
import com.ssafy.nanum.payment.domain.RefundReason;
import com.ssafy.nanum.payment.infrastructure.PaymentQueryMapper;
import com.ssafy.nanum.payment.pg.PaymentRefundCommand;
import com.ssafy.nanum.payment.pg.PgApprove;
import com.ssafy.nanum.payment.pg.PgClient;
import com.ssafy.nanum.global.response.PageResponse;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PG 호출(approve/refund)은 DB 트랜잭션에 묶지 않는다 — CLAUDE.md §7 결제 규칙.
 * 환불 마킹은 status='HELD' 가드가 걸린 단문 UPDATE 라 트랜잭션 없이도 멱등하다.
 */
@Service
public class PaymentService {

	private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
	private static final String PG_PROVIDER = "MOCK";

	private final PaymentRepository paymentRepository;
	private final PgClient pgClient;
	private final PaymentQueryMapper paymentQueryMapper;

	public PaymentService(PaymentRepository paymentRepository, PgClient pgClient, PaymentQueryMapper paymentQueryMapper) {
		this.paymentRepository = paymentRepository;
		this.pgClient = pgClient;
		this.paymentQueryMapper = paymentQueryMapper;
	}

	public PaymentReadyInfo prepareBidPayment(Long auctionId, Long payerId, Long payeeId, Long amount) {
		return new PaymentReadyInfo(
			amount,
			"auction-" + auctionId + "-bid-" + UUID.randomUUID(),
			"나눔터 경매 입찰 결제",
			PG_PROVIDER
		);
	}

	public PageResponse<MyPaymentResponse> getMyPayments(Long memberId, String role, Payment.Status status, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		String safeRole = normalizeRole(role);
		List<MyPaymentResponse> content = paymentQueryMapper.listByMember(memberId, safeRole, status, safeSize, offset);
		long totalElements = paymentQueryMapper.countByMember(memberId, safeRole, status);
		return PageResponse.of(content, safePage, safeSize, totalElements);
	}

	public PaymentApproval approveBidPayment(PaymentApproveCommand command) {
		if (!command.bidPrice().equals(command.amount())) {
			throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
		}
		PgApprove approve = pgClient.approve(command);
		if (!approve.approved()) {
			throw new BusinessException(ErrorCode.BID_PAYMENT_FAILED);
		}
		if (!command.amount().equals(approve.amount())) {
			throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
		}
		return new PaymentApproval(approve.pgProvider(), approve.paymentKey(), approve.orderId(), approve.amount());
	}

	@Transactional
	public Long hold(PaymentHoldCommand command) {
		if (command.amount() == null || command.amount() <= 0) {
			throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
		}
		Payment payment = Payment.held(
			command.bidId(),
			command.auctionId(),
			command.payerId(),
			command.payeeId(),
			command.amount(),
			command.pgProvider(),
			command.pgPaymentKey(),
			command.pgOrderId()
		);
		paymentRepository.save(payment);
		return payment.getPaymentId();
	}

	public void cancelApproved(PaymentApproval approval) {
		refundWithRetry(new PaymentRefundCommand(approval.paymentKey(), RefundReason.BID_REJECTED.name()));
	}

	public void refund(Long bidId, RefundReason reason) {
		paymentRepository.findHeldByBidId(bidId)
			.ifPresent(payment -> doRefund(payment, reason));
	}

	public void refundByTrade(Long tradeId, RefundReason reason) {
		paymentRepository.findHeldByTradeId(tradeId)
			.ifPresent(payment -> doRefund(payment, reason));
	}

	/** AFTER_COMMIT 환불이 유실됐을 때를 위한 보정 — 아직 HELD 인 환불 대상을 상태 기준으로 재발견한다. */
	public int retryPendingRefunds() {
		int refunded = 0;
		for (Payment payment : paymentRepository.listHeldWithFinishedBid()) {
			refunded += tryRefund(payment, RefundReason.OUTBID) ? 1 : 0;
		}
		for (Payment payment : paymentRepository.listHeldWithCanceledTrade()) {
			refunded += tryRefund(payment, RefundReason.TRADE_CANCELED) ? 1 : 0;
		}
		return refunded;
	}

	@Transactional
	public void settle(Long tradeId) {
		Payment payment = paymentRepository.findHeldByTradeIdForUpdate(tradeId)
			.orElseThrow(() -> settleFailure(tradeId));
		payment.settle();
		paymentRepository.save(payment);
	}

	@Transactional
	public void linkTrade(Long bidId, Long tradeId) {
		paymentRepository.linkTrade(bidId, tradeId);
	}

	private BusinessException settleFailure(Long tradeId) {
		return paymentRepository.findByTradeId(tradeId)
			.filter(payment -> payment.getStatus() == Payment.Status.SETTLED)
			.map(payment -> new BusinessException(ErrorCode.PAYMENT_ALREADY_SETTLED))
			.orElseGet(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
	}

	private void doRefund(Payment payment, RefundReason reason) {
		refundWithRetry(new PaymentRefundCommand(payment.getPgPaymentKey(), reason.name()));
		payment.refund(reason);
		paymentRepository.save(payment);
	}

	private boolean tryRefund(Payment payment, RefundReason reason) {
		try {
			doRefund(payment, reason);
			return true;
		} catch (RuntimeException exception) {
			log.warn("Pending refund retry failed. paymentId={}", payment.getPaymentId(), exception);
			return false;
		}
	}

	private void refundWithRetry(PaymentRefundCommand command) {
		for (int attempt = 1; attempt <= 3; attempt++) {
			if (pgClient.refund(command).refunded()) {
				return;
			}
		}
		throw new BusinessException(ErrorCode.INTERNAL_ERROR);
	}

	private String normalizeRole(String role) {
		if (role == null || role.isBlank()) {
			return "PAYER";
		}
		String normalized = role.trim().toUpperCase();
		return "PAYEE".equals(normalized) ? "PAYEE" : "PAYER";
	}
}
