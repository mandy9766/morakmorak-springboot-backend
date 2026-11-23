package com.ssafy.nanum.auction.domain.event;

public record BuyNowConfirmed(Long auctionId, Long postId, Long sellerId, Long buyerId, Long buyNowPrice) {
}
