package com.ssafy.nanum.post.domain;

import java.time.LocalDateTime;

public class PostImage {

	private Long imageId;
	private Long postId;
	private String imageUrl;
	private String originalFileName;
	private String storedFileName;
	private Integer sortOrder;
	private LocalDateTime createdAt;

	public PostImage() {
	}

	public static PostImage create(Long postId, String imageUrl, String originalFileName, String storedFileName,
		Integer sortOrder) {
		PostImage image = new PostImage();
		image.postId = postId;
		image.imageUrl = imageUrl;
		image.originalFileName = originalFileName;
		image.storedFileName = storedFileName;
		image.sortOrder = sortOrder;
		return image;
	}

	public Long getImageId() {
		return imageId;
	}

	public void setImageId(Long imageId) {
		this.imageId = imageId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public String getOriginalFileName() {
		return originalFileName;
	}

	public void setOriginalFileName(String originalFileName) {
		this.originalFileName = originalFileName;
	}

	public String getStoredFileName() {
		return storedFileName;
	}

	public void setStoredFileName(String storedFileName) {
		this.storedFileName = storedFileName;
	}

	public Integer getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
}
