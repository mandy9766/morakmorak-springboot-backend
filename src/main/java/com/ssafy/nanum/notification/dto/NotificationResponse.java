package com.ssafy.nanum.notification.dto;

import com.ssafy.nanum.notification.domain.Notification;
import java.time.LocalDateTime;

public record NotificationResponse(
	Long notificationId,
	Long memberId,
	String type,
	String title,
	String content,
	Long targetPostId,
	Long targetTradeId,
	Long targetChatRoomId,
	String targetUrl,
	boolean read,
	LocalDateTime readAt,
	LocalDateTime createdAt
) {

	public static NotificationResponse from(Notification notification) {
		return new NotificationResponse(
			notification.getNotificationId(),
			notification.getMemberId(),
			notification.getType().name(),
			notification.getTitle(),
			notification.getContent(),
			notification.getTargetPostId(),
			notification.getTargetTradeId(),
			notification.getTargetChatRoomId(),
			notification.getTargetUrl(),
			Boolean.TRUE.equals(notification.getRead()),
			notification.getReadAt(),
			notification.getCreatedAt()
		);
	}
}
