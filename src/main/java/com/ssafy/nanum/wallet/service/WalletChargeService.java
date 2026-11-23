package com.ssafy.nanum.wallet.service;

import com.ssafy.nanum.global.config.properties.PgProperties;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.member.repository.MemberMapper;
import com.ssafy.nanum.payment.application.command.PaymentApproveCommand;
import com.ssafy.nanum.payment.pg.PgApprove;
import com.ssafy.nanum.payment.pg.PgClient;
import com.ssafy.nanum.payment.pg.PgPayment;
import com.ssafy.nanum.wallet.domain.WalletCharge;
import com.ssafy.nanum.wallet.dto.ChargeConfirmRequest;
import com.ssafy.nanum.wallet.dto.ChargeReadyResponse;
import com.ssafy.nanum.wallet.dto.TossWebhookRequest;
import com.ssafy.nanum.wallet.dto.WalletBalanceResponse;
import com.ssafy.nanum.wallet.repository.WalletChargeMapper;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

@Service
public class WalletChargeService {

	private static final Logger log = LoggerFactory.getLogger(WalletChargeService.class);
	private static final String ORDER_NAME = "나눔터 포인트 충전";
	private static final int RECONCILE_LIMIT = 50;

	private final WalletChargeMapper walletChargeMapper;
	private final MemberMapper memberMapper;
	private final WalletService walletService;
	private final PgClient pgClient;
	private final PgProperties pgProperties;
	private final TransactionTemplate transactionTemplate;

	public WalletChargeService(
		WalletChargeMapper walletChargeMapper,
		MemberMapper memberMapper,
		WalletService walletService,
		PgClient pgClient,
		PgProperties pgProperties,
		TransactionTemplate transactionTemplate
	) {
		this.walletChargeMapper = walletChargeMapper;
		this.memberMapper = memberMapper;
		this.walletService = walletService;
		this.pgClient = pgClient;
		this.pgProperties = pgProperties;
		this.transactionTemplate = transactionTemplate;
	}

	@Transactional
	public ChargeReadyResponse prepare(Long memberId, Long amount) {
		validateAmount(amount);
		String orderId = createOrderId(memberId);
		String customerKey = ensurePaymentCustomerKey(memberId);
		WalletCharge charge = WalletCharge.ready(memberId, amount, pgProvider(), orderId, customerKey);
		walletChargeMapper.insert(charge);
		return toReadyResponse(charge);
	}

	public WalletBalanceResponse confirm(Long memberId, ChargeConfirmRequest request) {
		WalletCharge charge = walletChargeMapper.findByOrderId(request.orderId())
			.orElseThrow(() -> new BusinessException(ErrorCode.CHARGE_NOT_FOUND));
		validateCharge(memberId, charge, request.amount());

		if (charge.getStatus() == WalletCharge.Status.APPROVED) {
			validateApprovedPaymentKey(charge, request.paymentKey());
			return walletService.getBalance(memberId);
		}
		if (!isRecoverable(charge)) {
			throw new BusinessException(ErrorCode.CHARGE_INVALID_STATE);
		}
		validateRecoverablePaymentKey(charge, request.paymentKey());

		WalletCharge confirmingCharge = transitionToConfirming(charge, request.paymentKey());

		PgApprove approve = pgClient.approve(new PaymentApproveCommand(
			0L,
			memberId,
			confirmingCharge.getAmount(),
			request.amount(),
			request.paymentKey(),
			request.orderId(),
			confirmingCharge.getIdempotencyKey()
		));
		if (approve.unknown()) {
			markUnknown(request.orderId(), "APPROVE_UNKNOWN", "PG 승인 결과를 확인할 수 없습니다.");
			throw new BusinessException(ErrorCode.CHARGE_PENDING);
		}
		if (!approve.approved()) {
			markFailed(request.orderId(), "APPROVE_FAILED", "PG 승인에 실패했습니다.");
			throw new BusinessException(ErrorCode.CHARGE_FAILED);
		}
		if (!confirmingCharge.getAmount().equals(approve.amount())) {
			markUnknown(request.orderId(), "APPROVED_AMOUNT_MISMATCH", "PG 승인 금액이 주문 금액과 다릅니다.");
			throw new BusinessException(ErrorCode.CHARGE_AMOUNT_MISMATCH);
		}
		return transactionTemplate.execute(status -> applyApproved(memberId, request.orderId(), approve.paymentKey(), approve.amount()));
	}

	public WalletBalanceResponse chargeImmediately(Long memberId, Long amount, String paymentKey) {
		ChargeReadyResponse ready = prepare(memberId, amount);
		String resolvedPaymentKey = StringUtils.hasText(paymentKey)
			? paymentKey
			: "wallet-charge-" + UUID.randomUUID();
		return confirm(memberId, new ChargeConfirmRequest(resolvedPaymentKey, ready.orderId(), amount));
	}

	public void handleTossWebhook(TossWebhookRequest request) {
		if (request == null || !request.hasOrderId()) {
			return;
		}
		reconcileOrder(request.orderId());
	}

	public int reconcileRecoverableCharges() {
		LocalDateTime before = LocalDateTime.now().minusMinutes(2);
		int recovered = 0;
		for (WalletCharge charge : walletChargeMapper.listRecoverableBefore(before, RECONCILE_LIMIT)) {
			recovered += reconcileOrder(charge.getPgOrderId()) ? 1 : 0;
		}
		return recovered;
	}

	private boolean reconcileOrder(String orderId) {
		WalletCharge charge = walletChargeMapper.findByOrderId(orderId).orElse(null);
		if (charge == null || !isRecoverable(charge)) {
			return false;
		}
		Optional<PgPayment> payment = pgClient.findByOrderId(orderId);
		if (payment.isEmpty()) {
			if (isExpired(charge)) {
				transactionTemplate.executeWithoutResult(status -> walletChargeMapper.markExpiredIfRecoverable(orderId));
				return true;
			}
			transactionTemplate.executeWithoutResult(status -> walletChargeMapper.markChecked(orderId));
			return false;
		}
		PgPayment pgPayment = payment.get();
		if (pgPayment.isDone()) {
			if (!charge.getAmount().equals(pgPayment.amount())) {
				markUnknown(orderId, "LOOKUP_AMOUNT_MISMATCH", "PG 조회 금액이 주문 금액과 다릅니다.");
				return true;
			}
			transactionTemplate.execute(status -> applyApproved(charge.getMemberId(), orderId, pgPayment.paymentKey(), pgPayment.amount()));
			return true;
		}
		if (pgPayment.isFailedOrExpired()) {
			transactionTemplate.executeWithoutResult(status ->
				walletChargeMapper.markFailedIfRecoverable(orderId, "PG_" + pgPayment.status(), "PG 결제가 완료되지 않았습니다.")
			);
			return true;
		}
		transactionTemplate.executeWithoutResult(status -> walletChargeMapper.markChecked(orderId));
		return false;
	}

	private WalletCharge transitionToConfirming(WalletCharge charge, String paymentKey) {
		if (charge.getStatus() == WalletCharge.Status.CONFIRMING || charge.getStatus() == WalletCharge.Status.UNKNOWN) {
			return charge;
		}
		String idempotencyKey = "wallet-charge-confirm-" + charge.getChargeId();
		transactionTemplate.executeWithoutResult(status -> {
			int updatedRows = walletChargeMapper.markConfirmingIfReady(charge.getPgOrderId(), paymentKey, idempotencyKey);
			if (updatedRows == 0) {
				throw new BusinessException(ErrorCode.CHARGE_INVALID_STATE);
			}
		});
		return walletChargeMapper.findByOrderId(charge.getPgOrderId())
			.orElseThrow(() -> new BusinessException(ErrorCode.CHARGE_NOT_FOUND));
	}

	private WalletBalanceResponse applyApproved(Long memberId, String orderId, String paymentKey, Long amount) {
		WalletCharge charge = walletChargeMapper.findByOrderIdForUpdate(orderId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CHARGE_NOT_FOUND));
		validateCharge(memberId, charge, amount);
		if (charge.getStatus() == WalletCharge.Status.APPROVED) {
			validateApprovedPaymentKey(charge, paymentKey);
			return walletService.getBalance(memberId);
		}
		if (!isRecoverable(charge)) {
			throw new BusinessException(ErrorCode.CHARGE_INVALID_STATE);
		}
		int updatedRows = walletChargeMapper.markApprovedIfRecoverable(orderId, paymentKey);
		if (updatedRows == 0) {
			throw new BusinessException(ErrorCode.CHARGE_INVALID_STATE);
		}
		return walletService.deposit(memberId, amount, "CHARGE", charge.getChargeId());
	}

	private void markFailed(String orderId, String failureCode, String failureMessage) {
		transactionTemplate.executeWithoutResult(status ->
			walletChargeMapper.markFailedIfRecoverable(orderId, failureCode, failureMessage)
		);
	}

	private void markUnknown(String orderId, String failureCode, String failureMessage) {
		transactionTemplate.executeWithoutResult(status ->
			walletChargeMapper.markUnknownIfRecoverable(orderId, failureCode, failureMessage)
		);
	}

	private ChargeReadyResponse toReadyResponse(WalletCharge charge) {
		return new ChargeReadyResponse(
			charge.getChargeId(),
			charge.getAmount(),
			charge.getPgOrderId(),
			ORDER_NAME,
			charge.getPgProvider(),
			pgProperties.exposedClientKey(),
			charge.getCustomerKey()
		);
	}

	private String ensurePaymentCustomerKey(Long memberId) {
		Optional<String> current = memberMapper.findPaymentCustomerKey(memberId);
		if (current.isPresent() && StringUtils.hasText(current.get())) {
			return current.get();
		}
		String generated = createCustomerKey();
		memberMapper.updatePaymentCustomerKeyIfAbsent(memberId, generated);
		return memberMapper.findPaymentCustomerKey(memberId)
			.filter(StringUtils::hasText)
			.orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
	}

	private String createCustomerKey() {
		return "mc_" + UUID.randomUUID().toString().replace("-", "");
	}

	private String createOrderId(Long memberId) {
		return "wallet-charge-" + memberId + "-" + UUID.randomUUID();
	}

	private String pgProvider() {
		return pgProperties.normalizedProvider().toUpperCase();
	}

	private void validateCharge(Long memberId, WalletCharge charge, Long amount) {
		if (!Objects.equals(memberId, charge.getMemberId())) {
			throw new BusinessException(ErrorCode.CHARGE_NOT_FOUND);
		}
		if (!Objects.equals(amount, charge.getAmount())) {
			throw new BusinessException(ErrorCode.CHARGE_AMOUNT_MISMATCH);
		}
	}

	private void validateApprovedPaymentKey(WalletCharge charge, String paymentKey) {
		if (!Objects.equals(charge.getPgPaymentKey(), paymentKey)) {
			throw new BusinessException(ErrorCode.CHARGE_INVALID_STATE);
		}
	}

	private void validateRecoverablePaymentKey(WalletCharge charge, String paymentKey) {
		if (StringUtils.hasText(charge.getPgPaymentKey()) && !Objects.equals(charge.getPgPaymentKey(), paymentKey)) {
			throw new BusinessException(ErrorCode.CHARGE_INVALID_STATE);
		}
	}

	private boolean isRecoverable(WalletCharge charge) {
		return charge.getStatus() == WalletCharge.Status.READY
			|| charge.getStatus() == WalletCharge.Status.CONFIRMING
			|| charge.getStatus() == WalletCharge.Status.UNKNOWN;
	}

	private boolean isExpired(WalletCharge charge) {
		return charge.getRequestedAt() != null && charge.getRequestedAt().isBefore(LocalDateTime.now().minusMinutes(30));
	}

	private void validateAmount(Long amount) {
		if (amount == null || amount <= 0) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED, "금액은 0보다 커야 합니다.", "amount");
		}
	}
}
