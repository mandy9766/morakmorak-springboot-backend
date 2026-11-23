package com.ssafy.nanum.auction.dto;

public record AuctionBidBroadcast(
	Long auctionId,
	Long postId,
	Long currentPrice,
	String eventType,
	Long bidderCount
) {
}
