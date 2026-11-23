package com.ssafy.nanum.temperature.domain;

import java.time.LocalDateTime;

public class ThanksMessage {

	private Long thanksMessageId;
	private Long tradeId;
	private Long senderId;
	private Long receiverId;
	private String content;
	private LocalDateTime createdAt;
	private String senderNickname;

	public ThanksMessage() {
	}

	public static ThanksMessage create(Long tradeId, Long senderId, Long receiverId, String content) {
		ThanksMessage message = new ThanksMessage();
		message.tradeId = tradeId;
		message.senderId = senderId;
		message.receiverId = receiverId;
		message.content = content;
		return message;
	}

	public Long getThanksMessageId() {
		return thanksMessageId;
	}

	public void setThanksMessageId(Long thanksMessageId) {
		this.thanksMessageId = thanksMessageId;
	}

	public Long getTradeId() {
		return tradeId;
	}

	public void setTradeId(Long tradeId) {
		this.tradeId = tradeId;
	}

	public Long getSenderId() {
		return senderId;
	}

	public void setSenderId(Long senderId) {
		this.senderId = senderId;
	}

	public Long getReceiverId() {
		return receiverId;
	}

	public void setReceiverId(Long receiverId) {
		this.receiverId = receiverId;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public String getSenderNickname() {
		return senderNickname;
	}

	public void setSenderNickname(String senderNickname) {
		this.senderNickname = senderNickname;
	}
}
