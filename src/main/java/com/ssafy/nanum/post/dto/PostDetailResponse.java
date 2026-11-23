package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.auction.domain.Auction;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.domain.PostImage;
import java.time.LocalDateTime;
import java.util.List;

public record PostDetailResponse(
	Long postId,
	Long memberId,
	String title,
	String content,
	String tradeType,
	String status,
	String category,
	String region,
	String thumbnailUrl,
	Integer favoriteCount,
	Integer viewCount,
	LocalDateTime createdAt,
	LocalDateTime updatedAt,
	PostAuthorResponse author,
	List<PostImageResponse> images,
	PostAuctionResponse auction,
	Long tradeId,
	Long chatRoomId
) {

	public static PostDetailResponse from(Post post, Member author, List<PostImage> images, Auction auction, long bidderCount, Long tradeId, Long chatRoomId) {
		return new PostDetailResponse(
			post.getPostId(),
			post.getMemberId(),
			post.getTitle(),
			post.getContent(),
			post.getTradeType().name(),
			post.getStatus().name(),
			post.getCategory(),
			post.getLocation(),
			post.getThumbnailImageUrl(),
			post.getFavoriteCount(),
			post.getViewCount(),
			post.getCreatedAt(),
			post.getUpdatedAt(),
			PostAuthorResponse.from(author),
			images.stream().map(PostImageResponse::from).toList(),
			PostAuctionResponse.from(auction, bidderCount),
			tradeId,
			chatRoomId
		);
	}
}
