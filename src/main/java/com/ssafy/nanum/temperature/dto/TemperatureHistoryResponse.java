package com.ssafy.nanum.temperature.dto;

import com.ssafy.nanum.temperature.domain.TemperatureHistory;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TemperatureHistoryResponse(
	Long temperatureHistoryId,
	Long tradeId,
	BigDecimal changeValue,
	String reason,
	LocalDateTime createdAt
) {

	public static TemperatureHistoryResponse from(TemperatureHistory history) {
		return new TemperatureHistoryResponse(
			history.getTemperatureHistoryId(),
			history.getTradeId(),
			history.getChangeValue(),
			history.getReason(),
			history.getCreatedAt()
		);
	}
}
