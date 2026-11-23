package com.ssafy.nanum.chat.event;

public record ChatMessageSent(
	Long chatRoomId,
	Long senderId,
	Long receiverId,
	Long messageId,
	String preview
) {
}
