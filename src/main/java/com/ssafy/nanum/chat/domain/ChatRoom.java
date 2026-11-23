package com.ssafy.nanum.chat.domain;

import java.time.LocalDateTime;

public class ChatRoom {

	private Long chatRoomId;
	private Long tradeId;
	private Long sellerId;
	private Long buyerId;
	private Status status;
	private Long lastMessageId;
	private String lastMessageContent;
	private LocalDateTime lastMessageAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public ChatRoom() {
	}

	public static ChatRoom create(Long tradeId, Long sellerId, Long buyerId) {
		ChatRoom room = new ChatRoom();
		room.tradeId = tradeId;
		room.sellerId = sellerId;
		room.buyerId = buyerId;
		room.status = Status.ACTIVE;
		return room;
	}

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

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public Long getLastMessageId() {
		return lastMessageId;
	}

	public void setLastMessageId(Long lastMessageId) {
		this.lastMessageId = lastMessageId;
	}

	public String getLastMessageContent() {
		return lastMessageContent;
	}

	public void setLastMessageContent(String lastMessageContent) {
		this.lastMessageContent = lastMessageContent;
	}

	public LocalDateTime getLastMessageAt() {
		return lastMessageAt;
	}

	public void setLastMessageAt(LocalDateTime lastMessageAt) {
		this.lastMessageAt = lastMessageAt;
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

	public boolean isParticipant(Long memberId) {
		return sellerId != null && sellerId.equals(memberId)
			|| buyerId != null && buyerId.equals(memberId);
	}

	public boolean isClosed() {
		return status == Status.COMPLETED || status == Status.CANCELED || status == Status.BLOCKED;
	}

	public Long counterpartId(Long memberId) {
		if (sellerId != null && sellerId.equals(memberId)) {
			return buyerId;
		}
		if (buyerId != null && buyerId.equals(memberId)) {
			return sellerId;
		}
		return null;
	}

	public enum Status {
		ACTIVE,
		COMPLETED,
		CANCELED,
		BLOCKED
	}
}
