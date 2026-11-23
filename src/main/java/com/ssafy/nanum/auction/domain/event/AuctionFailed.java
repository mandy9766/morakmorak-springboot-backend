package com.ssafy.nanum.auction.domain.event;

public record AuctionFailed(Long auctionId, Long postId) {
}
