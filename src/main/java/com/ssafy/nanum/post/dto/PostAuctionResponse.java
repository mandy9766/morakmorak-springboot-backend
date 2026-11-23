package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.auction.domain.Auction;
import java.time.LocalDateTime;

public record PostAuctionResponse(
	Long auctionId,
	Long startPrice,
	Long currentPrice,
	Long buyNowPrice,
	Long bidUnit,
	LocalDateTime endAt,
	String status,
	Integer bidCount,
	Long bidderCount
) {

	public static PostAuctionResponse from(Auction auction, long bidderCount) {
		if (auction == null) {
			return null;
		}
		return new PostAuctionResponse(
			auction.getAuctionId(),
			auction.getStartPrice(),
			auction.getCurrentPrice(),
			auction.getBuyNowPrice(),
			auction.getBidUnit(),
			auction.getEndAt(),
			auction.getStatus().name(),
			auction.getBidCount(),
			bidderCount
		);
	}
}
