package com.ssafy.nanum.temperature.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TemperatureHistory {

	private Long temperatureHistoryId;
	private Long memberId;
	private Long tradeId;
	private BigDecimal changeValue;
	private String reason;
	private LocalDateTime createdAt;

	public TemperatureHistory() {
	}

	public static TemperatureHistory create(Long memberId, Long tradeId, BigDecimal changeValue, String reason) {
		TemperatureHistory history = new TemperatureHistory();
		history.memberId = memberId;
		history.tradeId = tradeId;
		history.changeValue = changeValue;
		history.reason = reason;
		return history;
	}

	public Long getTemperatureHistoryId() {
		return temperatureHistoryId;
	}

	public void setTemperatureHistoryId(Long temperatureHistoryId) {
		this.temperatureHistoryId = temperatureHistoryId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public Long getTradeId() {
		return tradeId;
	}

	public void setTradeId(Long tradeId) {
		this.tradeId = tradeId;
	}

	public BigDecimal getChangeValue() {
		return changeValue;
	}

	public void setChangeValue(BigDecimal changeValue) {
		this.changeValue = changeValue;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
}
