package com.ssafy.nanum.wallet.domain;

import java.time.LocalDateTime;

public class PointLedger {

	private Long ledgerId;
	private Long memberId;
	private Type type;
	private Long amount;
	private Long signedAmount;
	private Direction direction;
	private String refKey;
	private String refType;
	private Long refId;
	private LocalDateTime createdAt;

	public PointLedger() {
	}

	public static PointLedger create(Long memberId, Type type, Long amount, String refType, Long refId) {
		PointLedger ledger = new PointLedger();
		ledger.memberId = memberId;
		ledger.type = type;
		ledger.amount = amount;
		ledger.refType = refType;
		ledger.refId = refId;
		ledger.refKey = refType == null || refId == null ? null : refType + "-" + refId + "-" + type.name();
		return ledger;
	}

	public Long getLedgerId() {
		return ledgerId;
	}

	public void setLedgerId(Long ledgerId) {
		this.ledgerId = ledgerId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public Type getType() {
		return type;
	}

	public void setType(Type type) {
		this.type = type;
	}

	public Long getAmount() {
		return amount;
	}

	public void setAmount(Long amount) {
		this.amount = amount;
	}

	public Long getSignedAmount() {
		return signedAmount;
	}

	public void setSignedAmount(Long signedAmount) {
		this.signedAmount = signedAmount;
	}

	public Direction getDirection() {
		return direction;
	}

	public void setDirection(Direction direction) {
		this.direction = direction;
	}

	public String getRefKey() {
		return refKey;
	}

	public void setRefKey(String refKey) {
		this.refKey = refKey;
	}

	public String getRefType() {
		return refType;
	}

	public void setRefType(String refType) {
		this.refType = refType;
	}

	public Long getRefId() {
		return refId;
	}

	public void setRefId(Long refId) {
		this.refId = refId;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public enum Type {
		DEPOSIT,
		HOLD,
		RELEASE,
		SETTLE,
		BUYNOW
	}

	public enum Direction {
		IN,
		OUT,
		NEUTRAL
	}
}
