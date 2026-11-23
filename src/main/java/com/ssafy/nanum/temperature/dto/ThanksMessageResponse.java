package com.ssafy.nanum.temperature.dto;

import com.ssafy.nanum.temperature.domain.ThanksMessage;
import java.time.LocalDateTime;

public record ThanksMessageResponse(
	Long thanksMessageId,
	Long tradeId,
	Long senderId,
	String senderNickname,
	String content,
	LocalDateTime createdAt
) {

	public static ThanksMessageResponse from(ThanksMessage message) {
		return new ThanksMessageResponse(
			message.getThanksMessageId(),
			message.getTradeId(),
			message.getSenderId(),
			message.getSenderNickname(),
			message.getContent(),
			message.getCreatedAt()
		);
	}
}
