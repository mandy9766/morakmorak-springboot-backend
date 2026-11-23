package com.ssafy.nanum.auction.dto;

public record BidPaymentReadyResponse(
	Long auctionId,
	Long bidderId,
	Long bidPrice,
	Long amount,
	String orderId,
	String orderName,
	String pgProvider
) {
}
