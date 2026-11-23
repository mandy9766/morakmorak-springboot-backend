package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.post.domain.Post;

public record PostCreateResponse(
	Long postId,
	String title,
	String tradeType,
	String status,
	String thumbnailImageUrl
) {

	public static PostCreateResponse from(Post post) {
		return new PostCreateResponse(
			post.getPostId(),
			post.getTitle(),
			post.getTradeType().name(),
			post.getStatus().name(),
			post.getThumbnailImageUrl()
		);
	}
}
