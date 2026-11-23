package com.ssafy.nanum.wallet.domain;

import java.time.LocalDateTime;

public class Wallet {

	private Long memberId;
	private Long available;
	private Long held;
	private Long version;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public Wallet() {
	}

	public Long total() {
		return safe(available) + safe(held);
	}

	private long safe(Long amount) {
		return amount == null ? 0L : amount;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public Long getAvailable() {
		return available;
	}

	public void setAvailable(Long available) {
		this.available = available;
	}

	public Long getHeld() {
		return held;
	}

	public void setHeld(Long held) {
		this.held = held;
	}

	public Long getVersion() {
		return version;
	}

	public void setVersion(Long version) {
		this.version = version;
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
}
