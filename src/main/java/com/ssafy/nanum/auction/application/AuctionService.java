package com.ssafy.nanum.auction.application;

import com.ssafy.nanum.auction.domain.Auction;
import com.ssafy.nanum.auction.domain.AuctionRepository;
import com.ssafy.nanum.auction.dto.BidConfirmResponse;
import com.ssafy.nanum.auction.dto.BidHistoryResponse;
import com.ssafy.nanum.auction.dto.BidPaymentReadyResponse;
import com.ssafy.nanum.auction.dto.BuyNowConfirmResponse;
import com.ssafy.nanum.auction.dto.BuyNowPaymentReadyResponse;
import com.ssafy.nanum.auction.dto.MyBidResponse;
import com.ssafy.nanum.auction.domain.Bid;
import com.ssafy.nanum.auction.infrastructure.MyBidQueryMapper;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.lock.DistributedLock;
import com.ssafy.nanum.global.response.PageResponse;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.service.PostLookupService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuctionService {

	private final AuctionRepository auctionRepository;
	private final PostLookupService postLookupService;
	private final AuctionConfirmProcessor confirmProcessor;
	private final MyBidQueryMapper myBidQueryMapper;

	public AuctionService(
		AuctionRepository auctionRepository,
		PostLookupService postLookupService,
		AuctionConfirmProcessor confirmProcessor,
		MyBidQueryMapper myBidQueryMapper
	) {
		this.auctionRepository = auctionRepository;
		this.postLookupService = postLookupService;
		this.confirmProcessor = confirmProcessor;
		this.myBidQueryMapper = myBidQueryMapper;
	}

	@Transactional
	public Auction createForPost(Long postId, Long startPrice, Long buyNowPrice, LocalDateTime endAt) {
		Auction auction = Auction.create(postId, startPrice, buyNowPrice, endAt);
		auctionRepository.save(auction);
		return auction;
	}

	@DistributedLock(key = "'auction:' + #auctionId")
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public BidConfirmResponse placeBid(Long auctionId, Long bidderId, Long bidPrice) {
		return confirmProcessor.confirmBid(auctionId, bidderId, bidPrice);
	}

	@Deprecated
	public BidPaymentReadyResponse requestBidPayment(Long auctionId, Long bidderId, Long bidPrice) {
		BidConfirmResponse response = placeBid(auctionId, bidderId, bidPrice);
		return new BidPaymentReadyResponse(response.auctionId(), bidderId, bidPrice, bidPrice, null, "나눔터 경매 입찰", "WALLET");
	}

	@Deprecated
	public BidConfirmResponse confirmBidPayment(
		Long auctionId,
		Long bidderId,
		Long bidPrice,
		Long amount,
		String paymentKey,
		String orderId
	) {
		if (!bidPrice.equals(amount)) {
			throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
		}
		return placeBid(auctionId, bidderId, bidPrice);
	}

	@DistributedLock(key = "'auction:' + #auctionId")
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public BuyNowConfirmResponse buyNow(Long auctionId, Long buyerId) {
		return confirmProcessor.confirmBuyNow(auctionId, buyerId);
	}

	@Deprecated
	public BuyNowPaymentReadyResponse requestBuyNowPayment(Long auctionId, Long buyerId) {
		Auction auction = loadForUpdate(auctionId);
		Long sellerId = sellerIdOf(auction);
		auction.validateBuyNow(buyerId, sellerId, LocalDateTime.now());
		Long buyNowPrice = auction.requireBuyNowPrice();
		return new BuyNowPaymentReadyResponse(auctionId, buyerId, buyNowPrice, null, "나눔터 즉시구매", "WALLET");
	}

	@Deprecated
	public BuyNowConfirmResponse confirmBuyNowPayment(
		Long auctionId,
		Long buyerId,
		Long amount,
		String paymentKey,
		String orderId
	) {
		return buyNow(auctionId, buyerId);
	}

	public Auction closeEndedAuction(Long auctionId) {
		return confirmProcessor.closeEndedAuction(auctionId);
	}

	@Transactional
	public void markSold(Long auctionId) {
		Auction auction = loadForUpdate(auctionId);
		auction.markSold();
		auctionRepository.save(auction);
	}

	@Transactional
	public void cancel(Long auctionId) {
		Auction auction = loadForUpdate(auctionId);
		auction.cancel();
		auctionRepository.save(auction);
	}

	public Auction findByPostId(Long postId) {
		return auctionRepository.findByPostId(postId).orElse(null);
	}

	public boolean hasBids(Long postId) {
		Auction auction = auctionRepository.findByPostId(postId).orElse(null);
		return auction != null && auction.getBidCount() != null && auction.getBidCount() > 0;
	}

	public List<Long> findOpenEndedBefore(LocalDateTime now) {
		return auctionRepository.findOpenEndedBefore(now);
	}

	public PageResponse<BidHistoryResponse> getBidHistory(Long auctionId, int page, int size) {
		if (auctionRepository.findById(auctionId).isEmpty()) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_FOUND);
		}
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		List<BidHistoryResponse> content = auctionRepository.listBids(auctionId, safeSize, offset).stream()
			.map(BidHistoryResponse::from)
			.toList();
		long totalElements = auctionRepository.countBids(auctionId);
		return PageResponse.of(content, safePage, safeSize, totalElements);
	}

	public List<Long> listDistinctBidderIds(Long auctionId) {
		return auctionRepository.listDistinctBidderIds(auctionId);
	}

	public long countDistinctBidders(Long auctionId) {
		return auctionRepository.countDistinctBidders(auctionId);
	}

	public PageResponse<MyBidResponse> getMyBids(Long memberId, Bid.Status status, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 50));
		int offset = safePage * safeSize;
		List<MyBidResponse> content = myBidQueryMapper.listByMember(memberId, status, safeSize, offset);
		long totalElements = myBidQueryMapper.countByMember(memberId, status);
		return PageResponse.of(content, safePage, safeSize, totalElements);
	}

	public Map<Long, Auction> mapByPostIds(List<Long> postIds) {
		if (postIds == null || postIds.isEmpty()) {
			return Map.of();
		}
		return auctionRepository.listByPostIds(postIds).stream()
			.collect(Collectors.toMap(Auction::getPostId, auction -> auction));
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
}
