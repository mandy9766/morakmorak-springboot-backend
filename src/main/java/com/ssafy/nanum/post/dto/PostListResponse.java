package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.auction.domain.Auction;
import com.ssafy.nanum.post.domain.Post;
import java.time.LocalDateTime;

public record PostListResponse(
	Long postId,
	String title,
	String tradeType,
	String status,
	String category,
	String region,
	String thumbnailUrl,
	Integer favoriteCount,
	Integer viewCount,
	LocalDateTime createdAt,
	Long currentPrice,
	Long buyNowPrice,
	Integer bidCount,
	LocalDateTime auctionEndAt,
	String auctionStatus
) {

	public static PostListResponse from(Post post, Auction auction) {
		return new PostListResponse(
			post.getPostId(),
			post.getTitle(),
			post.getTradeType().name(),
			post.getStatus().name(),
			post.getCategory(),
			post.getLocation(),
			post.getThumbnailImageUrl(),
			post.getFavoriteCount(),
			post.getViewCount(),
			post.getCreatedAt(),
			auction == null ? null : auction.getCurrentPrice(),
			auction == null ? null : auction.getBuyNowPrice(),
			auction == null ? null : auction.getBidCount(),
			auction == null ? null : auction.getEndAt(),
			auction == null ? null : auction.getStatus().name()
		);
	}
}
