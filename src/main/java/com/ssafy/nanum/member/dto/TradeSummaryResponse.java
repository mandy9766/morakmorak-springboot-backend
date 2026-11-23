package com.ssafy.nanum.member.dto;

public record TradeSummaryResponse(
	long totalCount,
	long inProgressCount,
	long completedCount,
	long canceledCount
) {

	public TradeSummaryResponse(Long totalCount, Long inProgressCount, Long completedCount, Long canceledCount) {
		this(
			totalCount == null ? 0 : totalCount,
			inProgressCount == null ? 0 : inProgressCount,
			completedCount == null ? 0 : completedCount,
			canceledCount == null ? 0 : canceledCount
		);
	}

	public static TradeSummaryResponse empty() {
		return new TradeSummaryResponse(0, 0, 0, 0);
	}
}
