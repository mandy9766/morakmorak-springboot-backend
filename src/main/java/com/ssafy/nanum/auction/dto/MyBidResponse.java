package com.ssafy.nanum.auction.dto;

import java.time.LocalDateTime;

public class MyBidResponse {

	private Long auctionId;
	private Long postId;
	private String title;
	private String thumbnailUrl;
	private Long myBidPrice;
	private String bidStatus;
	private Long currentPrice;
	private String auctionStatus;
	private LocalDateTime endAt;
	private LocalDateTime bidAt;

	public Long getAuctionId() {
		return auctionId;
	}

	public void setAuctionId(Long auctionId) {
		this.auctionId = auctionId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getThumbnailUrl() {
		return thumbnailUrl;
	}

	public void setThumbnailUrl(String thumbnailUrl) {
		this.thumbnailUrl = thumbnailUrl;
	}

	public Long getMyBidPrice() {
		return myBidPrice;
	}

	public void setMyBidPrice(Long myBidPrice) {
		this.myBidPrice = myBidPrice;
	}

	public String getBidStatus() {
		return bidStatus;
	}

	public void setBidStatus(String bidStatus) {
		this.bidStatus = bidStatus;
	}

	public Long getCurrentPrice() {
		return currentPrice;
	}

	public void setCurrentPrice(Long currentPrice) {
		this.currentPrice = currentPrice;
	}

	public String getAuctionStatus() {
		return auctionStatus;
	}

	public void setAuctionStatus(String auctionStatus) {
		this.auctionStatus = auctionStatus;
	}

	public LocalDateTime getEndAt() {
		return endAt;
	}

	public void setEndAt(LocalDateTime endAt) {
		this.endAt = endAt;
	}

	public LocalDateTime getBidAt() {
		return bidAt;
	}

	public void setBidAt(LocalDateTime bidAt) {
		this.bidAt = bidAt;
	}
}
