package com.ssafy.nanum.auction.domain;

import java.time.LocalDateTime;

public record AuctionPeriod(LocalDateTime startAt, LocalDateTime endAt) {

	public AuctionPeriod {
		if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
			throw new IllegalArgumentException("auction period must have startAt before endAt");
		}
	}
}
