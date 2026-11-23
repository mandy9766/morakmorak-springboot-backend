package com.ssafy.nanum.chat.dto;

import com.ssafy.nanum.chat.domain.Message;
import java.time.LocalDateTime;

public record ChatMessageResponse(
	Long messageId,
	Long chatRoomId,
	Long senderId,
	String content,
	String messageType,
	ChatLocationResponse location,
	boolean mine,
	LocalDateTime createdAt
) {

	public static ChatMessageResponse from(Message message, Long viewerId) {
		return new ChatMessageResponse(
			message.getMessageId(),
			message.getChatRoomId(),
			message.getSenderId(),
			message.getContent(),
			message.getMessageType().name(),
			ChatLocationResponse.from(message.getLocation()),
			message.getSenderId() != null && message.getSenderId().equals(viewerId),
			message.getCreatedAt()
		);
	}
}
