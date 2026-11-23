package com.ssafy.nanum.auction.dto;

public record BuyNowPaymentReadyResponse(
	Long auctionId,
	Long buyerId,
	Long amount,
	String orderId,
	String orderName,
	String pgProvider
) {
}
