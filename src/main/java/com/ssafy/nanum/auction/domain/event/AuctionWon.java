package com.ssafy.nanum.auction.domain.event;

public record AuctionWon(Long auctionId, Long postId, Long winningBidId, Long winnerId, Long finalPrice) {
}
