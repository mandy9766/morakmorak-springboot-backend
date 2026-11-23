package com.ssafy.nanum.wallet.domain;

import java.time.LocalDateTime;

public class WalletCharge {

	private Long chargeId;
	private Long memberId;
	private Long amount;
	private Status status;
	private String pgProvider;
	private String pgOrderId;
	private String pgPaymentKey;
	private String customerKey;
	private String idempotencyKey;
	private String failureCode;
	private String failureMessage;
	private LocalDateTime requestedAt;
	private LocalDateTime approvedAt;
	private LocalDateTime failedAt;
	private LocalDateTime canceledAt;
	private LocalDateTime refundedAt;
	private LocalDateTime lastCheckedAt;
	private LocalDateTime unknownAt;
	private LocalDateTime expiredAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public WalletCharge() {
	}

	public static WalletCharge ready(Long memberId, Long amount, String pgProvider, String pgOrderId, String customerKey) {
		WalletCharge charge = new WalletCharge();
		charge.memberId = memberId;
		charge.amount = amount;
		charge.status = Status.READY;
		charge.pgProvider = pgProvider;
		charge.pgOrderId = pgOrderId;
		charge.customerKey = customerKey;
		return charge;
	}

	public Long getChargeId() {
		return chargeId;
	}

	public void setChargeId(Long chargeId) {
		this.chargeId = chargeId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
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

	public String getPgOrderId() {
		return pgOrderId;
	}

	public void setPgOrderId(String pgOrderId) {
		this.pgOrderId = pgOrderId;
	}

	public String getPgPaymentKey() {
		return pgPaymentKey;
	}

	public void setPgPaymentKey(String pgPaymentKey) {
		this.pgPaymentKey = pgPaymentKey;
	}

	public String getCustomerKey() {
		return customerKey;
	}

	public void setCustomerKey(String customerKey) {
		this.customerKey = customerKey;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public void setIdempotencyKey(String idempotencyKey) {
		this.idempotencyKey = idempotencyKey;
	}

	public String getFailureCode() {
		return failureCode;
	}

	public void setFailureCode(String failureCode) {
		this.failureCode = failureCode;
	}

	public String getFailureMessage() {
		return failureMessage;
	}

	public void setFailureMessage(String failureMessage) {
		this.failureMessage = failureMessage;
	}

	public LocalDateTime getRequestedAt() {
		return requestedAt;
	}

	public void setRequestedAt(LocalDateTime requestedAt) {
		this.requestedAt = requestedAt;
	}

	public LocalDateTime getApprovedAt() {
		return approvedAt;
	}

	public void setApprovedAt(LocalDateTime approvedAt) {
		this.approvedAt = approvedAt;
	}

	public LocalDateTime getFailedAt() {
		return failedAt;
	}

	public void setFailedAt(LocalDateTime failedAt) {
		this.failedAt = failedAt;
	}

	public LocalDateTime getCanceledAt() {
		return canceledAt;
	}

	public void setCanceledAt(LocalDateTime canceledAt) {
		this.canceledAt = canceledAt;
	}

	public LocalDateTime getRefundedAt() {
		return refundedAt;
	}

	public void setRefundedAt(LocalDateTime refundedAt) {
		this.refundedAt = refundedAt;
	}

	public LocalDateTime getLastCheckedAt() {
		return lastCheckedAt;
	}

	public void setLastCheckedAt(LocalDateTime lastCheckedAt) {
		this.lastCheckedAt = lastCheckedAt;
	}

	public LocalDateTime getUnknownAt() {
		return unknownAt;
	}

	public void setUnknownAt(LocalDateTime unknownAt) {
		this.unknownAt = unknownAt;
	}

	public LocalDateTime getExpiredAt() {
		return expiredAt;
	}

	public void setExpiredAt(LocalDateTime expiredAt) {
		this.expiredAt = expiredAt;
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
		READY,
		CONFIRMING,
		APPROVED,
		FAILED,
		UNKNOWN,
		EXPIRED,
		CANCELED,
		REFUNDED
	}
}
