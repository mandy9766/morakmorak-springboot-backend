package com.ssafy.nanum.chat.domain;

import java.time.LocalDateTime;

public class ChatRoomRead {

	private Long chatRoomReadId;
	private Long chatRoomId;
	private Long memberId;
	private Long lastReadMessageId;
	private LocalDateTime lastReadAt;
	private LocalDateTime updatedAt;

	public ChatRoomRead() {
	}

	public Long getChatRoomReadId() {
		return chatRoomReadId;
	}

	public void setChatRoomReadId(Long chatRoomReadId) {
		this.chatRoomReadId = chatRoomReadId;
	}

	public Long getChatRoomId() {
		return chatRoomId;
	}

	public void setChatRoomId(Long chatRoomId) {
		this.chatRoomId = chatRoomId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public Long getLastReadMessageId() {
		return lastReadMessageId;
	}

	public void setLastReadMessageId(Long lastReadMessageId) {
		this.lastReadMessageId = lastReadMessageId;
	}

	public LocalDateTime getLastReadAt() {
		return lastReadAt;
	}

	public void setLastReadAt(LocalDateTime lastReadAt) {
		this.lastReadAt = lastReadAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}
}
