package com.ssafy.nanum.payment.domain;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.time.LocalDateTime;

public class Payment {

	private Long paymentId;
	private Long bidId;
	private Long auctionId;
	private Long tradeId;
	private Long payerId;
	private Long payeeId;
	private Long amount;
	private Status status;
	private String pgProvider;
	private String pgPaymentKey;
	private String pgOrderId;
	private String pgRefundKey;
	private RefundReason refundReason;
	private LocalDateTime heldAt;
	private LocalDateTime refundedAt;
	private LocalDateTime settledAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public Payment() {
	}

	public static Payment held(
		Long bidId,
		Long auctionId,
		Long payerId,
		Long payeeId,
		Long amount,
		String pgProvider,
		String pgPaymentKey,
		String pgOrderId
	) {
		Payment payment = new Payment();
		payment.bidId = bidId;
		payment.auctionId = auctionId;
		payment.payerId = payerId;
		payment.payeeId = payeeId;
		payment.amount = amount;
		payment.status = Status.HELD;
		payment.pgProvider = pgProvider;
		payment.pgPaymentKey = pgPaymentKey;
		payment.pgOrderId = pgOrderId;
		return payment;
	}

	/** HELD → SETTLED (거래 완료 시 판매자 정산). */
	public void settle() {
		requireHeld();
		status = Status.SETTLED;
	}

	/** HELD → REFUNDED (상위 입찰·거래 취소). */
	public void refund(RefundReason reason) {
		requireHeld();
		if (reason == null) {
			throw new BusinessException(ErrorCode.PAYMENT_INVALID_STATE);
		}
		status = Status.REFUNDED;
		refundReason = reason;
	}

	public boolean isNew() {
		return paymentId == null;
	}

	private void requireHeld() {
		if (status != Status.HELD) {
			throw new BusinessException(ErrorCode.PAYMENT_INVALID_STATE);
		}
	}

	public Long getPaymentId() {
		return paymentId;
	}

	public void setPaymentId(Long paymentId) {
		this.paymentId = paymentId;
	}

	public Long getBidId() {
		return bidId;
	}

	public void setBidId(Long bidId) {
		this.bidId = bidId;
	}

	public Long getAuctionId() {
		return auctionId;
	}

	public void setAuctionId(Long auctionId) {
		this.auctionId = auctionId;
	}

	public Long getTradeId() {
		return tradeId;
	}

	public void setTradeId(Long tradeId) {
		this.tradeId = tradeId;
	}

	public Long getPayerId() {
		return payerId;
	}

	public void setPayerId(Long payerId) {
		this.payerId = payerId;
	}

	public Long getPayeeId() {
		return payeeId;
	}

	public void setPayeeId(Long payeeId) {
		this.payeeId = payeeId;
	}

	public Long getAmount() {
		return amount;
	}

	public void setAmount(Long amount) {
		this.amount = amount;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public String getPgProvider() {
		return pgProvider;
	}

	public void setPgProvider(String pgProvider) {
		this.pgProvider = pgProvider;
	}

	public String getPgPaymentKey() {
		return pgPaymentKey;
	}

	public void setPgPaymentKey(String pgPaymentKey) {
		this.pgPaymentKey = pgPaymentKey;
	}

	public String getPgOrderId() {
		return pgOrderId;
	}

	public void setPgOrderId(String pgOrderId) {
		this.pgOrderId = pgOrderId;
	}

	public String getPgRefundKey() {
		return pgRefundKey;
	}

	public void setPgRefundKey(String pgRefundKey) {
		this.pgRefundKey = pgRefundKey;
	}

	public RefundReason getRefundReason() {
		return refundReason;
	}

	public void setRefundReason(RefundReason refundReason) {
		this.refundReason = refundReason;
	}

	public LocalDateTime getHeldAt() {
		return heldAt;
	}

	public void setHeldAt(LocalDateTime heldAt) {
		this.heldAt = heldAt;
	}

	public LocalDateTime getRefundedAt() {
		return refundedAt;
	}

	public void setRefundedAt(LocalDateTime refundedAt) {
		this.refundedAt = refundedAt;
	}

	public LocalDateTime getSettledAt() {
		return settledAt;
	}

	public void setSettledAt(LocalDateTime settledAt) {
		this.settledAt = settledAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum Status {
		HELD,
		REFUNDED,
		SETTLED
	}
}
