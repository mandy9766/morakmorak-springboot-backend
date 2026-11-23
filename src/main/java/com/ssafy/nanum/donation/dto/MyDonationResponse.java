package com.ssafy.nanum.donation.dto;

import java.time.LocalDateTime;

public class MyDonationResponse {

	private Long applicationId;
	private Long postId;
	private String title;
	private String thumbnailUrl;
	private String providerNickname;
	private String candidateStatus;
	private String message;
	private LocalDateTime appliedAt;

	public Long getApplicationId() { return applicationId; }
	public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

	public Long getPostId() { return postId; }
	public void setPostId(Long postId) { this.postId = postId; }

	public String getTitle() { return title; }
	public void setTitle(String title) { this.title = title; }

	public String getThumbnailUrl() { return thumbnailUrl; }
	public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

	public String getProviderNickname() { return providerNickname; }
	public void setProviderNickname(String providerNickname) { this.providerNickname = providerNickname; }

	public String getCandidateStatus() { return candidateStatus; }
	public void setCandidateStatus(String candidateStatus) { this.candidateStatus = candidateStatus; }

	public String getMessage() { return message; }
	public void setMessage(String message) { this.message = message; }

	public LocalDateTime getAppliedAt() { return appliedAt; }
	public void setAppliedAt(LocalDateTime appliedAt) { this.appliedAt = appliedAt; }
}
