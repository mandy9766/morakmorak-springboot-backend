package com.ssafy.nanum.member.dto;

import com.ssafy.nanum.member.domain.Member;
import java.math.BigDecimal;

public record MyPageResponse(
	Long memberId,
	String email,
	String nickname,
	String profileImageUrl,
	BigDecimal temperature,
	String role,
	String status,
	TradeSummaryResponse tradeSummary
) {

	public static MyPageResponse from(Member member, TradeSummaryResponse tradeSummary) {
		return new MyPageResponse(
			member.getMemberId(),
			member.getEmail(),
			member.getNickname(),
			member.getProfileImageUrl(),
			member.getTemperature(),
			member.getRole().name(),
			member.getStatus().name(),
			tradeSummary == null ? TradeSummaryResponse.empty() : tradeSummary
		);
	}
}
