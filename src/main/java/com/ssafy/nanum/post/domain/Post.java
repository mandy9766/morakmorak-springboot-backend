package com.ssafy.nanum.post.domain;

import java.time.LocalDateTime;

public class Post {

	private Long postId;
	private Long memberId;
	private String title;
	private String content;
	private TradeType tradeType;
	private Status status;
	private String category;
	private String location;
	private String thumbnailImageUrl;
	private Integer viewCount;
	private Integer favoriteCount;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public Post() {
	}

	public static Post create(Long memberId, String title, String content, TradeType tradeType, String category,
		String location, String thumbnailImageUrl) {
		Post post = new Post();
		post.memberId = memberId;
		post.title = title;
		post.content = content;
		post.tradeType = tradeType;
		post.status = Status.OPEN;
		post.category = category;
		post.location = location;
		post.thumbnailImageUrl = thumbnailImageUrl;
		post.viewCount = 0;
		post.favoriteCount = 0;
		return post;
	}

	public boolean isOwner(Long memberId) {
		return this.memberId != null && this.memberId.equals(memberId);
	}

	public boolean isEditable() {
		return status == Status.OPEN;
	}

	public void update(String title, String content, String category, String location, String thumbnailImageUrl) {
		this.title = title;
		this.content = content;
		this.category = category;
		this.location = location;
		this.thumbnailImageUrl = thumbnailImageUrl;
	}

	public void changeStatus(Status status) {
		this.status = status;
	}

	public void increaseView() {
		this.viewCount = this.viewCount == null ? 1 : this.viewCount + 1;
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

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public TradeType getTradeType() {
		return tradeType;
	}

	public void setTradeType(TradeType tradeType) {
		this.tradeType = tradeType;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public String getThumbnailImageUrl() {
		return thumbnailImageUrl;
	}

	public void setThumbnailImageUrl(String thumbnailImageUrl) {
		this.thumbnailImageUrl = thumbnailImageUrl;
	}

	public Integer getViewCount() {
		return viewCount;
	}

	public void setViewCount(Integer viewCount) {
		this.viewCount = viewCount;
	}

	public Integer getFavoriteCount() {
		return favoriteCount;
	}

	public void setFavoriteCount(Integer favoriteCount) {
		this.favoriteCount = favoriteCount;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum TradeType {
		DONATION,
		AUCTION
	}

	public enum Status {
		OPEN,
		RESERVED,
		IN_TRADE,
		COMPLETED,
		CANCELED,
		HIDDEN,
		DELETED
	}
}
