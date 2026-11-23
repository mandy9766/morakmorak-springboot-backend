package com.ssafy.nanum.auction.application;

import com.ssafy.nanum.auction.domain.Auction;
import com.ssafy.nanum.auction.domain.AuctionRepository;
import com.ssafy.nanum.auction.dto.BidConfirmResponse;
import com.ssafy.nanum.auction.dto.BuyNowConfirmResponse;
import com.ssafy.nanum.chat.service.ChatRoomService;
import com.ssafy.nanum.global.common.Money;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.service.PostLookupService;
import com.ssafy.nanum.post.service.PostStatusService;
import com.ssafy.nanum.trade.application.TradeStartService;
import com.ssafy.nanum.wallet.service.WalletService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 경매 확정 DB 반영 트랜잭션 경계. W-A에서는 입찰/즉시구매 자금을 PG가 아니라 지갑 포인트로 보관한다.
 */
@Service
public class AuctionConfirmProcessor {

	private final AuctionRepository auctionRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final PostLookupService postLookupService;
	private final PostStatusService postStatusService;
	private final WalletService walletService;
	private final TradeStartService tradeStartService;
	private final ChatRoomService chatRoomService;

	public AuctionConfirmProcessor(
		AuctionRepository auctionRepository,
		ApplicationEventPublisher eventPublisher,
		PostLookupService postLookupService,
		PostStatusService postStatusService,
		WalletService walletService,
		TradeStartService tradeStartService,
		ChatRoomService chatRoomService
	) {
		this.auctionRepository = auctionRepository;
		this.eventPublisher = eventPublisher;
		this.postLookupService = postLookupService;
		this.postStatusService = postStatusService;
		this.walletService = walletService;
		this.tradeStartService = tradeStartService;
		this.chatRoomService = chatRoomService;
	}

	@Transactional
	public BidConfirmResponse confirmBid(Long auctionId, Long bidderId, Long bidPrice) {
		Auction auction = loadForUpdate(auctionId);
		Long sellerId = sellerIdOf(auction);
		auction.placeBid(bidderId, Money.of(bidPrice), sellerId);
		Long previousWinningBidId = auction.getPreviousWinningBidId();
		Long previousWinningBidderId = auction.getPreviousWinningBidderId();
		Long previousWinningBidPrice = auction.getPreviousWinningBidPrice();
		auctionRepository.save(auction);

		walletService.hold(bidderId, bidPrice, "BID", auction.getWinningBidId());
		releasePreviousBid(previousWinningBidId, previousWinningBidderId, previousWinningBidPrice);
		publishEvents(auction);
		return BidConfirmResponse.of(auction, null);
	}

	@Transactional
	public BuyNowConfirmResponse confirmBuyNow(Long auctionId, Long buyerId) {
		Auction auction = loadForUpdate(auctionId);
		Long buyNowPrice = auction.requireBuyNowPrice();
		Long sellerId = sellerIdOf(auction);
		auction.buyNow(buyerId, sellerId);
		Long previousWinningBidId = auction.getPreviousWinningBidId();
		Long previousWinningBidderId = auction.getPreviousWinningBidderId();
		Long previousWinningBidPrice = auction.getPreviousWinningBidPrice();
		auctionRepository.save(auction);

		walletService.holdBuyNow(buyerId, buyNowPrice, "BID", auction.getWinningBidId());
		releasePreviousBid(previousWinningBidId, previousWinningBidderId, previousWinningBidPrice);
		Long tradeId = startTrade(auction, sellerId, buyerId, buyNowPrice);
		Long chatRoomId = chatRoomService.createForTrade(tradeId, sellerId, buyerId);
		chatRoomService.addTradeStartedSystemMessage(chatRoomId);
		publishEvents(auction);
		return BuyNowConfirmResponse.of(auction, null, tradeId, chatRoomId);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Auction closeEndedAuction(Long auctionId) {
		Auction auction = loadForUpdate(auctionId);
		Long sellerId = sellerIdOf(auction);
		auction.close();
		auctionRepository.save(auction);

		if (auction.getStatus() == Auction.Status.RESERVED && auction.getWinningBidId() != null) {
			Long winnerId = auction.getWinningBidderId();
			Long tradeId = startTrade(auction, sellerId, winnerId, auction.getCurrentPrice());
			Long chatRoomId = chatRoomService.createForTrade(tradeId, sellerId, winnerId);
			chatRoomService.addTradeStartedSystemMessage(chatRoomId);
		}

		publishEvents(auction);
		return auction;
	}

	/** 거래 생성과 동시에 §8 전이 — Auction RESERVED→IN_TRADE, Post OPEN→RESERVED. */
	private Long startTrade(Auction auction, Long sellerId, Long buyerId, Long finalPrice) {
		Long tradeId = tradeStartService.createAuctionTrade(
			auction.getPostId(),
			auction.getAuctionId(),
			sellerId,
			buyerId,
			finalPrice
		);
		auction.markInTrade();
		auctionRepository.save(auction);
		postStatusService.markReserved(auction.getPostId());
		return tradeId;
	}

	private void releasePreviousBid(Long previousWinningBidId, Long previousWinningBidderId, Long previousWinningBidPrice) {
		if (previousWinningBidderId == null || previousWinningBidPrice == null) {
			return;
		}
		walletService.release(
			previousWinningBidderId,
			previousWinningBidPrice,
			"BID",
			previousWinningBidId
		);
	}

	private Auction loadForUpdate(Long auctionId) {
		return auctionRepository.findByIdForUpdate(auctionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.AUCTION_NOT_FOUND));
	}

	private Long sellerIdOf(Auction auction) {
		Post post = postLookupService.getById(auction.getPostId());
		if (post.getTradeType() != Post.TradeType.AUCTION) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_FOUND);
		}
		return post.getMemberId();
	}

	private void publishEvents(Auction auction) {
		for (Object event : auction.pullEvents()) {
			eventPublisher.publishEvent(event);
		}
	}
}
