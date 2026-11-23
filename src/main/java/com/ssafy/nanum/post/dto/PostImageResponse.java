package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.post.domain.PostImage;

public record PostImageResponse(
	Long imageId,
	String imageUrl,
	String originalFileName,
	Integer sortOrder
) {

	public static PostImageResponse from(PostImage image) {
		return new PostImageResponse(
			image.getImageId(),
			image.getImageUrl(),
			image.getOriginalFileName(),
			image.getSortOrder()
		);
	}
}
