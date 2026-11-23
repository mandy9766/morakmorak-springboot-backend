package com.ssafy.nanum.auction.domain.event;

import java.time.LocalDateTime;

public record AuctionExtended(
	Long auctionId,
	Long postId,
	LocalDateTime newEndAt
) {
}
