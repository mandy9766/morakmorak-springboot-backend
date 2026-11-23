package com.ssafy.nanum.trade.domain;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;

/** 거래 당사자 값 객체 — provider ≠ receiver 불변식 (DDD §7.3). */
public record TradeParticipants(Long providerId, Long receiverId) {

	public TradeParticipants {
		if (providerId == null || receiverId == null || providerId.equals(receiverId)) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE, "거래 당사자가 올바르지 않습니다.", null);
		}
	}
}
