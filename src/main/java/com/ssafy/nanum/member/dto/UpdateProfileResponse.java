package com.ssafy.nanum.member.dto;

import com.ssafy.nanum.member.domain.Member;

public record UpdateProfileResponse(
	Long memberId,
	String nickname,
	String profileImageUrl
) {

	public static UpdateProfileResponse from(Member member) {
		return new UpdateProfileResponse(
			member.getMemberId(),
			member.getNickname(),
			member.getProfileImageUrl()
		);
	}
}
