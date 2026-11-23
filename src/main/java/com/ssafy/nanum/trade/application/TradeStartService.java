package com.ssafy.nanum.trade.application;

import com.ssafy.nanum.trade.domain.Trade;
import com.ssafy.nanum.trade.domain.TradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TradeStartService {

	private final TradeRepository tradeRepository;

	public TradeStartService(TradeRepository tradeRepository) {
		this.tradeRepository = tradeRepository;
	}

	@Transactional
	public Long createAuctionTrade(Long postId, Long auctionId, Long providerId, Long receiverId, Long finalPrice) {
		Trade trade = Trade.forAuction(postId, auctionId, providerId, receiverId, finalPrice);
		tradeRepository.save(trade);
		return trade.getTradeId();
	}
}
