package com.ssafy.nanum.trade.domain;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;

public record Cancellation(Reason reason, String detail) {

	public Cancellation {
		if (reason == null) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		if (detail != null && detail.length() > 500) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
	}

	public enum Reason {
		BUYER_REQUESTED,
		SELLER_REQUESTED,
		MUTUAL_AGREEMENT,
		NO_SHOW,
		ETC
	}
}
