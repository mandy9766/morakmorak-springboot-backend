package com.ssafy.nanum.chat.event;

import java.time.LocalDateTime;

public record ChatRoomLastMessageChanged(
	Long chatRoomId,
	Long messageId,
	String content,
	LocalDateTime createdAt
) {
}
