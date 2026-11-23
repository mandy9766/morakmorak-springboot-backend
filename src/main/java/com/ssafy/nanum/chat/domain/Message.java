package com.ssafy.nanum.chat.domain;

import java.time.LocalDateTime;

public class Message {

	private Long messageId;
	private Long chatRoomId;
	private Long senderId;
	private String content;
	private MessageType messageType;
	private MessageLocation location;
	private LocalDateTime deletedAt;
	private LocalDateTime createdAt;

	public Message() {
	}

	public static Message system(Long chatRoomId, String content) {
		Message message = new Message();
		message.chatRoomId = chatRoomId;
		message.senderId = null;
		message.content = content;
		message.messageType = MessageType.SYSTEM;
		return message;
	}

	public static Message text(Long chatRoomId, Long senderId, String content) {
		Message message = new Message();
		message.chatRoomId = chatRoomId;
		message.senderId = senderId;
		message.content = content;
		message.messageType = MessageType.TEXT;
		return message;
	}

	public static Message location(Long chatRoomId, Long senderId, String content, MessageLocation location) {
		Message message = new Message();
		message.chatRoomId = chatRoomId;
		message.senderId = senderId;
		message.content = content;
		message.messageType = MessageType.LOCATION;
		message.location = location;
		return message;
	}

	public Long getMessageId() {
		return messageId;
	}

	public void setMessageId(Long messageId) {
		this.messageId = messageId;
	}

	public Long getChatRoomId() {
		return chatRoomId;
	}

	public void setChatRoomId(Long chatRoomId) {
		this.chatRoomId = chatRoomId;
	}

	public Long getSenderId() {
		return senderId;
	}

	public void setSenderId(Long senderId) {
		this.senderId = senderId;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public MessageType getMessageType() {
		return messageType;
	}

	public void setMessageType(MessageType messageType) {
		this.messageType = messageType;
	}

	public MessageLocation getLocation() {
		return location;
	}

	public void setLocation(MessageLocation location) {
		this.location = location;
	}

	public LocalDateTime getDeletedAt() {
		return deletedAt;
	}

	public void setDeletedAt(LocalDateTime deletedAt) {
		this.deletedAt = deletedAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public enum MessageType {
		TEXT,
		IMAGE,
		SYSTEM,
		LOCATION
	}
}
