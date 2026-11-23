package com.ssafy.nanum.auction.domain.event;

public record BidPlaced(Long auctionId, Long postId, Long sellerId, Long bidderId, Long bidPrice) {
}
