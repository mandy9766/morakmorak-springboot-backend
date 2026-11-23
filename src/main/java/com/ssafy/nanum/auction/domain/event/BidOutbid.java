package com.ssafy.nanum.auction.domain.event;

public record BidOutbid(
	Long auctionId,
	Long postId,
	Long outbidBidId,
	Long outbidMemberId,
	Long newBidderId,
	Long bidPrice
) {
}
