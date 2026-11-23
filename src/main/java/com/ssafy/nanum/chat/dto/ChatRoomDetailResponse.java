package com.ssafy.nanum.chat.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ChatRoomDetailResponse {

	private Long chatRoomId;
	private Long tradeId;
	private Long postId;
	private String postTitle;
	private String thumbnailImageUrl;
	private String tradeType;
	private String tradeStatus;
	private String roomStatus;
	private Long sellerId;
	private Long buyerId;
	private Long counterpartId;
	private String counterpartNickname;
	private String counterpartProfileImageUrl;
	private BigDecimal counterpartTemperature;
	private Long finalPrice;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public Long getChatRoomId() {
		return chatRoomId;
	}

	public void setChatRoomId(Long chatRoomId) {
		this.chatRoomId = chatRoomId;
	}

	public Long getTradeId() {
		return tradeId;
	}

	public void setTradeId(Long tradeId) {
		this.tradeId = tradeId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public String getPostTitle() {
		return postTitle;
	}

	public void setPostTitle(String postTitle) {
		this.postTitle = postTitle;
	}

	public String getThumbnailImageUrl() {
		return thumbnailImageUrl;
	}

	public void setThumbnailImageUrl(String thumbnailImageUrl) {
		this.thumbnailImageUrl = thumbnailImageUrl;
	}

	public String getTradeType() {
		return tradeType;
	}

	public void setTradeType(String tradeType) {
		this.tradeType = tradeType;
	}

	public String getTradeStatus() {
		return tradeStatus;
	}

	public void setTradeStatus(String tradeStatus) {
		this.tradeStatus = tradeStatus;
	}

	public String getRoomStatus() {
		return roomStatus;
	}

	public void setRoomStatus(String roomStatus) {
		this.roomStatus = roomStatus;
	}

	public Long getSellerId() {
		return sellerId;
	}

	public void setSellerId(Long sellerId) {
		this.sellerId = sellerId;
	}

	public Long getBuyerId() {
		return buyerId;
	}

	public void setBuyerId(Long buyerId) {
		this.buyerId = buyerId;
	}

	public Long getCounterpartId() {
		return counterpartId;
	}

	public void setCounterpartId(Long counterpartId) {
		this.counterpartId = counterpartId;
	}

	public String getCounterpartNickname() {
		return counterpartNickname;
	}

	public void setCounterpartNickname(String counterpartNickname) {
		this.counterpartNickname = counterpartNickname;
	}

	public String getCounterpartProfileImageUrl() {
		return counterpartProfileImageUrl;
	}

	public void setCounterpartProfileImageUrl(String counterpartProfileImageUrl) {
		this.counterpartProfileImageUrl = counterpartProfileImageUrl;
	}

	public BigDecimal getCounterpartTemperature() {
		return counterpartTemperature;
	}

	public void setCounterpartTemperature(BigDecimal counterpartTemperature) {
		this.counterpartTemperature = counterpartTemperature;
	}

	public Long getFinalPrice() {
		return finalPrice;
	}

	public void setFinalPrice(Long finalPrice) {
		this.finalPrice = finalPrice;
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

	public String getMyRole(Long memberId) {
		return sellerId != null && sellerId.equals(memberId) ? "SELLER" : "BUYER";
	}

	public ChatCounterpartResponse getCounterpart() {
		return new ChatCounterpartResponse(
			counterpartId,
			counterpartNickname,
			counterpartProfileImageUrl,
			counterpartTemperature
		);
	}
}
