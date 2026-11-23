package com.ssafy.nanum.auth.dto;

import com.ssafy.nanum.member.domain.Member;
import java.math.BigDecimal;

public record MemberSummaryResponse(
	Long memberId,
	String email,
	String nickname,
	String profileImageUrl,
	BigDecimal temperature,
	String role,
	String status
) {

	public static MemberSummaryResponse from(Member member) {
		return new MemberSummaryResponse(
			member.getMemberId(),
			member.getEmail(),
			member.getNickname(),
			member.getProfileImageUrl(),
			member.getTemperature(),
			member.getRole().name(),
			member.getStatus().name()
		);
	}
}
