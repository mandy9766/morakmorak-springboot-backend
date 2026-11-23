package com.ssafy.nanum.auction.dto;

import com.ssafy.nanum.auction.domain.Bid;
import java.time.LocalDateTime;

public record BidHistoryResponse(
	Long bidId,
	Long auctionId,
	Long bidderId,
	Long bidPrice,
	String status,
	LocalDateTime createdAt
) {
	public static BidHistoryResponse from(Bid bid) {
		return new BidHistoryResponse(
			bid.getBidId(),
			bid.getAuctionId(),
			bid.getMemberId(),
			bid.getBidPrice(),
			bid.getStatus().name(),
			bid.getCreatedAt()
		);
	}
}
