package com.ssafy.nanum.trade.infrastructure;

import com.ssafy.nanum.trade.domain.Trade;
import com.ssafy.nanum.trade.domain.TradeRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class TradeRepositoryImpl implements TradeRepository {

	private final TradeMapper tradeMapper;

	public TradeRepositoryImpl(TradeMapper tradeMapper) {
		this.tradeMapper = tradeMapper;
	}

	@Override
	public void save(Trade trade) {
		if (trade.isNew()) {
			tradeMapper.insert(trade);
		} else if (trade.isCanceled()) {
			tradeMapper.updateCancellation(trade);
		} else {
			tradeMapper.updateStatus(trade);
		}
	}

	@Override
	public Optional<Trade> findActiveByPostIdForUpdate(Long postId) {
		return tradeMapper.findActiveByPostIdForUpdate(postId);
	}

	@Override
	public Optional<Trade> findByIdForUpdate(Long tradeId) {
		return tradeMapper.findByIdForUpdate(tradeId);
	}
}
