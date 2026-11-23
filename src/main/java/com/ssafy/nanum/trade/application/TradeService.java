package com.ssafy.nanum.trade.application;

import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.donation.application.DonationCancellationService;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.member.dto.TradeSummaryResponse;
import com.ssafy.nanum.post.service.PostService;
import com.ssafy.nanum.temperature.service.TemperatureService;
import com.ssafy.nanum.trade.domain.Cancellation;
import com.ssafy.nanum.trade.domain.Trade;
import com.ssafy.nanum.trade.domain.TradeRepository;
import com.ssafy.nanum.trade.dto.GivenDonationCountResponse;
import com.ssafy.nanum.trade.dto.MyTradeResponse;
import com.ssafy.nanum.trade.infrastructure.TradeQueryMapper;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.wallet.service.WalletService;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 거래 애플리케이션 서비스. 거래 상태 전이를 오케스트레이션하며 컨텍스트 간 호출은 상대 서비스로 한다 (DDD §9.2).
 */
@Service
@Transactional(readOnly = true)
public class TradeService {

	private final TradeRepository tradeRepository;
	private final PostService postService;
	private final AuctionService auctionService;
	private final TemperatureService temperatureService;
	private final WalletService walletService;
	private final ApplicationEventPublisher eventPublisher;
	private final TradeQueryMapper tradeQueryMapper;
	private final DonationCancellationService donationCancellationService;

	public TradeService(
		TradeRepository tradeRepository,
		PostService postService,
		AuctionService auctionService,
		TemperatureService temperatureService,
		WalletService walletService,
		ApplicationEventPublisher eventPublisher,
		TradeQueryMapper tradeQueryMapper,
		DonationCancellationService donationCancellationService
	) {
		this.tradeRepository = tradeRepository;
		this.postService = postService;
		this.auctionService = auctionService;
		this.temperatureService = temperatureService;
		this.walletService = walletService;
		this.eventPublisher = eventPublisher;
		this.tradeQueryMapper = tradeQueryMapper;
		this.donationCancellationService = donationCancellationService;
	}

	public PageResponse<MyTradeResponse> getMyTrades(Long memberId, String role, Trade.Status status, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		String safeRole = normalizeRole(role);
		List<MyTradeResponse> content = tradeQueryMapper.listByMember(memberId, safeRole, status, safeSize, offset);
		long totalElements = tradeQueryMapper.countByMember(memberId, safeRole, status);
		return PageResponse.of(content, safePage, safeSize, totalElements);
	}

	public TradeSummaryResponse getMyTradeSummary(Long memberId) {
		TradeSummaryResponse summary = tradeQueryMapper.summarizeByMember(memberId);
		return summary == null ? TradeSummaryResponse.empty() : summary;
	}

	public Map<Long, Long> countGivenDonationsByMemberIds(List<Long> memberIds) {
		if (memberIds == null || memberIds.isEmpty()) {
			return Map.of();
		}
		return tradeQueryMapper.countGivenDonationsByMemberIds(memberIds).stream()
			.collect(Collectors.toMap(
				GivenDonationCountResponse::memberId,
				row -> row.givenCount() == null ? 0L : row.givenCount()
			));
	}

	/** 나눔 신청자 선택 시 거래 생성 (IN_TRADE). 호출자(DonationService)의 트랜잭션에 합류. */
	@Transactional
	public Long createDonationTrade(Long postId, Long candidateId, Long providerId, Long receiverId) {
		Trade trade = Trade.forDonation(postId, candidateId, providerId, receiverId);
		tradeRepository.save(trade);
		return trade.getTradeId();
	}

	/**
	 * 나눔 완료 (F32, §3.5 단일 트랜잭션). 거래 COMPLETED + 게시글 COMPLETED + 양측 온도 +0.5.
	 * 채팅방 COMPLETED·시스템 메시지는 {@code TradeCompleted} 이벤트로 AFTER_COMMIT 처리한다.
	 */
	@Transactional
	public void completeDonation(Long postId, Long callerId) {
		Trade trade = tradeRepository.findActiveByPostIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(ErrorCode.TRADE_NOT_FOUND));
		trade.completeByDonation(callerId);
		tradeRepository.save(trade);

		postService.markCompleted(postId);
		temperatureService.increaseForTradeCompletion(trade.getTradeId(), trade.getProviderId(), trade.getReceiverId());

		publishEvents(trade);
	}

	@Transactional
	public void completeAuctionTrade(Long tradeId, Long callerId) {
		Trade trade = tradeRepository.findByIdForUpdate(tradeId)
			.orElseThrow(() -> new BusinessException(ErrorCode.TRADE_NOT_FOUND));
		trade.completeByBuyer(callerId);
		tradeRepository.save(trade);

		walletService.settleTrade(trade.getReceiverId(), trade.getProviderId(), trade.getFinalPrice(), trade.getTradeId());
		postService.markCompleted(trade.getPostId());
		auctionService.markSold(trade.getAuctionId());
		temperatureService.increaseForTradeCompletion(trade.getTradeId(), trade.getProviderId(), trade.getReceiverId());

		publishEvents(trade);
	}

	@Transactional
	public void sendThanksMessage(Long tradeId, Long senderId, String content) {
		Trade trade = tradeRepository.findByIdForUpdate(tradeId)
			.orElseThrow(() -> new BusinessException(ErrorCode.TRADE_NOT_FOUND));
		if (trade.getStatus() != Trade.Status.COMPLETED) {
			throw new BusinessException(ErrorCode.THANKS_MESSAGE_INVALID_STATE);
		}
		Long receiverId = thanksReceiverId(trade, senderId);
		temperatureService.createThanksMessage(tradeId, senderId, receiverId, content);
	}

	@Transactional
	public void cancel(Long tradeId, Long callerId, Cancellation cancellation) {
		Trade trade = tradeRepository.findByIdForUpdate(tradeId)
			.orElseThrow(() -> new BusinessException(ErrorCode.TRADE_NOT_FOUND));
		trade.cancel(callerId, cancellation);
		tradeRepository.save(trade);

		if (trade.getTradeType() == Trade.TradeType.AUCTION) {
			// 보관 포인트 해제는 PaymentEventListener 가 TradeCanceled AFTER_COMMIT 으로 처리한다.
			auctionService.cancel(trade.getAuctionId());
			postService.markCanceled(trade.getPostId());
		} else {
			donationCancellationService.reopenWaitingAfterTradeCanceled(trade.getPostId());
			postService.reopenDonationAfterTradeCanceled(trade.getPostId());
		}

		publishEvents(trade);
	}

	private void publishEvents(Trade trade) {
		for (Object event : trade.pullEvents()) {
			eventPublisher.publishEvent(event);
		}
	}

	private String normalizeRole(String role) {
		if (role == null || role.isBlank()) {
			return null;
		}
		String normalized = role.trim().toUpperCase();
		return switch (normalized) {
			case "SELLER", "BUYER" -> normalized;
			default -> null;
		};
	}

	private Long thanksReceiverId(Trade trade, Long senderId) {
		if (trade.getProviderId().equals(senderId)) {
			return trade.getReceiverId();
		}
		if (trade.getReceiverId().equals(senderId)) {
			return trade.getProviderId();
		}
		throw new BusinessException(ErrorCode.FORBIDDEN);
	}
}
