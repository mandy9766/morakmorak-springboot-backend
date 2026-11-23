package com.ssafy.nanum.auction.dto;

import com.ssafy.nanum.auction.domain.Auction;

public record BidConfirmResponse(
	Long auctionId,
	Long bidId,
	Long paymentId,
	Long currentPrice,
	Integer bidCount,
	String status
) {

	public static BidConfirmResponse of(Auction auction, Long paymentId) {
		return new BidConfirmResponse(
			auction.getAuctionId(),
			auction.getWinningBidId(),
			paymentId,
			auction.getCurrentPrice(),
			auction.getBidCount(),
			auction.getStatus().name()
		);
	}
}
