package com.ssafy.nanum.trade.domain.event;

/**
 * 거래가 완료되었을 때 발행. 과거형 (DDD §8).
 * AFTER_COMMIT 후속: 채팅방 COMPLETED + 시스템 메시지, (경매)정산·알림 등 — 구독자가 처리.
 */
public record TradeCompleted(
	Long tradeId,
	Long postId,
	Long providerId,
	Long receiverId,
	String tradeType,
	Long finalPrice
) {
}
