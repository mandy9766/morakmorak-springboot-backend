package com.ssafy.nanum.trade.domain;

import java.util.Optional;

/** 거래 애그리거트 리포지토리(도메인 인터페이스). 구현은 infrastructure 가 MyBatis 로 제공. */
public interface TradeRepository {

	/** 신규면 insert, 기존이면 상태/시각 update (완료·취소 영속화). */
	void save(Trade trade);

	/** 거래 완료/취소 경합 직렬화 — post 의 진행 중 거래를 FOR UPDATE 로 잠그고 조회 (DDD §9.3). */
	Optional<Trade> findActiveByPostIdForUpdate(Long postId);

	Optional<Trade> findByIdForUpdate(Long tradeId);
}
