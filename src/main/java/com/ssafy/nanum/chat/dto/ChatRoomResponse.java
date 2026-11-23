package com.ssafy.nanum.chat.dto;

import java.time.LocalDateTime;

public record ChatRoomResponse(
	Long chatRoomId,
	Long tradeId,
	Long postId,
	String postTitle,
	String thumbnailImageUrl,
	String tradeType,
	String tradeStatus,
	String roomStatus,
	String myRole,
	ChatCounterpartResponse counterpart,
	Long finalPrice,
	String lastMessageContent,
	LocalDateTime lastMessageAt,
	long unreadCount
) {

	public static ChatRoomResponse from(ChatRoomSummary summary, Long memberId) {
		String myRole = summary.getSellerId().equals(memberId) ? "SELLER" : "BUYER";
		return new ChatRoomResponse(
			summary.getChatRoomId(),
			summary.getTradeId(),
			summary.getPostId(),
			summary.getPostTitle(),
			summary.getThumbnailImageUrl(),
			summary.getTradeType(),
			summary.getTradeStatus(),
			summary.getRoomStatus(),
			myRole,
			new ChatCounterpartResponse(
				summary.getCounterpartId(),
				summary.getCounterpartNickname(),
				summary.getCounterpartProfileImageUrl(),
				summary.getCounterpartTemperature()
			),
			summary.getFinalPrice(),
			summary.getLastMessageContent(),
			summary.getLastMessageAt(),
			summary.getUnreadCount()
		);
	}

	public static ChatRoomResponse from(ChatRoomDetailResponse detail, Long memberId, long unreadCount) {
		return new ChatRoomResponse(
			detail.getChatRoomId(),
			detail.getTradeId(),
			detail.getPostId(),
			detail.getPostTitle(),
			detail.getThumbnailImageUrl(),
			detail.getTradeType(),
			detail.getTradeStatus(),
			detail.getRoomStatus(),
			detail.getMyRole(memberId),
			detail.getCounterpart(),
			detail.getFinalPrice(),
			null,
			null,
			unreadCount
		);
	}
}
