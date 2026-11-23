package com.ssafy.nanum.trade.infrastructure;

import com.ssafy.nanum.trade.domain.Trade;
import java.util.Optional;
import org.apache.ibatis.annotations.Param;

public interface TradeMapper {

	void insert(Trade trade);

	Optional<Trade> findActiveByPostIdForUpdate(@Param("postId") Long postId);

	Optional<Trade> findByIdForUpdate(@Param("tradeId") Long tradeId);

	void updateStatus(Trade trade);

	void updateCancellation(Trade trade);
}
