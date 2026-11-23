package com.ssafy.nanum.trade.domain.event;

public record TradeCanceled(
	Long tradeId,
	Long postId,
	Long providerId,
	Long receiverId,
	String tradeType,
	String reason,
	Long finalPrice
) {
}
