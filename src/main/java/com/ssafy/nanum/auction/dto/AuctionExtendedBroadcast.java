package com.ssafy.nanum.auction.dto;

import java.time.LocalDateTime;

public record AuctionExtendedBroadcast(
	Long auctionId,
	Long postId,
	LocalDateTime newEndAt,
	String eventType
) {
}
