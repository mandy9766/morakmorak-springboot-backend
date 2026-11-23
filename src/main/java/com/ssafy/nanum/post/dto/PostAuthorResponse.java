package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.member.domain.Member;

public record PostAuthorResponse(
	Long memberId,
	String nickname,
	String profileImageUrl,
	String status
) {

	public static PostAuthorResponse from(Member member) {
		return new PostAuthorResponse(
			member.getMemberId(),
			member.getNickname(),
			member.getProfileImageUrl(),
			member.getStatus().name()
		);
	}
}
