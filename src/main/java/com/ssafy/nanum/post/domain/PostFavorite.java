package com.ssafy.nanum.post.domain;

import java.time.LocalDateTime;

public class PostFavorite {

	private Long favoriteId;
	private Long postId;
	private Long memberId;
	private LocalDateTime createdAt;

	public PostFavorite() {
	}

	public static PostFavorite create(Long postId, Long memberId) {
		PostFavorite favorite = new PostFavorite();
		favorite.postId = postId;
		favorite.memberId = memberId;
		return favorite;
	}

	public Long getFavoriteId() {
		return favoriteId;
	}

	public void setFavoriteId(Long favoriteId) {
		this.favoriteId = favoriteId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
}
