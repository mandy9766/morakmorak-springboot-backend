package com.ssafy.nanum.auction.dto;

import com.ssafy.nanum.auction.domain.Auction;

public record BuyNowConfirmResponse(
	Long auctionId,
	Long bidId,
	Long paymentId,
	Long tradeId,
	Long chatRoomId,
	Long currentPrice,
	Integer bidCount,
	String status
) {

	public static BuyNowConfirmResponse of(Auction auction, Long paymentId, Long tradeId, Long chatRoomId) {
		return new BuyNowConfirmResponse(
			auction.getAuctionId(),
			auction.getWinningBidId(),
			paymentId,
			tradeId,
			chatRoomId,
			auction.getCurrentPrice(),
			auction.getBidCount(),
			auction.getStatus().name()
		);
	}
}
