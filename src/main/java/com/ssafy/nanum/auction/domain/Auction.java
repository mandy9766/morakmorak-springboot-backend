package com.ssafy.nanum.auction.domain;

import com.ssafy.nanum.auction.domain.event.AuctionFailed;
import com.ssafy.nanum.auction.domain.event.AuctionExtended;
import com.ssafy.nanum.auction.domain.event.AuctionWon;
import com.ssafy.nanum.auction.domain.event.BidOutbid;
import com.ssafy.nanum.auction.domain.event.BidPlaced;
import com.ssafy.nanum.auction.domain.event.BuyNowConfirmed;
import com.ssafy.nanum.global.common.Money;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Auction {

	private static final Duration SOFT_CLOSE_WINDOW = Duration.ofSeconds(60);

	private Long auctionId;
	private Long postId;
	private Long startPrice;
	private Long currentPrice;
	private Long buyNowPrice;
	private Long bidUnit;
	private LocalDateTime startAt;
	private LocalDateTime endAt;
	private LocalDateTime closedAt;
	private Status status;
	private Long winningBidId;
	private Integer bidCount;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	private transient Bid winningBid;
	private transient Bid pendingBid;
	private transient Long previousWinningBidId;
	private transient Long previousWinningBidderId;
	private transient Long previousWinningBidPrice;
	private transient Long lostExceptBidId;
	private transient ChangeType changeType = ChangeType.NONE;
	private final transient List<Object> events = new ArrayList<>();

	public Auction() {
	}

	public static Auction create(Long postId, Long startPrice, Long buyNowPrice, LocalDateTime endAt) {
		return open(postId, Money.of(startPrice), buyNowPrice == null ? null : Money.of(buyNowPrice),
			new AuctionPeriod(LocalDateTime.now(), endAt));
	}

	public static Auction open(Long postId, Money startPrice, Money buyNowPrice, AuctionPeriod period) {
		Auction auction = new Auction();
		auction.postId = postId;
		auction.startPrice = startPrice.amount();
		auction.currentPrice = startPrice.amount();
		auction.buyNowPrice = buyNowPrice == null ? null : buyNowPrice.amount();
		auction.bidUnit = 100L;
		auction.startAt = period.startAt();
		auction.endAt = period.endAt();
		auction.status = Status.OPEN;
		auction.bidCount = 0;
		return auction;
	}

	public void placeBid(Long bidderId, Money bidPrice, Long sellerId) {
		placeBid(bidderId, bidPrice, sellerId, LocalDateTime.now());
	}

	public void placeBid(Long bidderId, Money bidPrice, Long sellerId, LocalDateTime now) {
		validateBid(bidderId, bidPrice, sellerId, now);

		previousWinningBidId = winningBidId;
		previousWinningBidderId = winningBid == null ? null : winningBid.getMemberId();
		previousWinningBidPrice = winningBid == null ? null : winningBid.getBidPrice();
		pendingBid = Bid.winning(auctionId, bidderId, bidPrice);
		currentPrice = bidPrice.amount();
		bidCount = safeBidCount() + 1;
		winningBid = pendingBid;
		changeType = ChangeType.BID_PLACED;

		events.add(new BidPlaced(auctionId, postId, sellerId, bidderId, bidPrice.amount()));
		if (previousWinningBidId != null) {
			events.add(new BidOutbid(auctionId, postId, previousWinningBidId, previousWinningBidderId, bidderId, bidPrice.amount()));
		}
		extendIfClosingSoon(now);
	}

	/** 검증 순서는 §7 고정: ① OPEN·마감 전 ② 판매자 본인 아님 ③ 금액. */
	public void validateBid(Long bidderId, Money bidPrice, Long sellerId, LocalDateTime now) {
		validateOpen(now);
		validateBidder(bidderId, sellerId);
		validateBidPrice(bidPrice);
	}

	public void buyNow(Long buyerId, Long sellerId) {
		buyNow(buyerId, sellerId, LocalDateTime.now());
	}

	public void buyNow(Long buyerId, Long sellerId, LocalDateTime now) {
		validateBuyNow(buyerId, sellerId, now);

		previousWinningBidId = winningBidId;
		previousWinningBidderId = winningBid == null ? null : winningBid.getMemberId();
		previousWinningBidPrice = winningBid == null ? null : winningBid.getBidPrice();
		pendingBid = Bid.won(auctionId, buyerId, Money.of(buyNowPrice));
		currentPrice = buyNowPrice;
		bidCount = safeBidCount() + 1;
		status = Status.RESERVED;
		closedAt = now;
		winningBid = pendingBid;
		changeType = ChangeType.BUY_NOW;

		events.add(new BuyNowConfirmed(auctionId, postId, sellerId, buyerId, buyNowPrice));
		if (previousWinningBidId != null) {
			events.add(new BidOutbid(auctionId, postId, previousWinningBidId, previousWinningBidderId, buyerId, buyNowPrice));
		}
	}

	public void validateBuyNow(Long buyerId, Long sellerId, LocalDateTime now) {
		validateOpen(now);
		validateBidder(buyerId, sellerId);
		if (buyNowPrice == null) {
			throw new BusinessException(ErrorCode.BUY_NOW_NOT_ALLOWED);
		}
	}

	public void close() {
		close(LocalDateTime.now());
	}

	public void close(LocalDateTime now) {
		if (status != Status.OPEN) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_OPEN);
		}
		closedAt = now;
		changeType = ChangeType.CLOSED;

		if (winningBidId == null && winningBid == null) {
			status = Status.FAILED;
			events.add(new AuctionFailed(auctionId, postId));
			return;
		}

		status = Status.RESERVED;
		Long winnerBidId = winningBidId;
		Long winnerId = winningBid == null ? null : winningBid.getMemberId();
		lostExceptBidId = winnerBidId;
		events.add(new AuctionWon(auctionId, postId, winnerBidId, winnerId, currentPrice));
	}

	public void markInTrade() {
		if (status != Status.RESERVED) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_OPEN);
		}
		status = Status.IN_TRADE;
		changeType = ChangeType.STATUS_CHANGED;
	}

	public void markSold() {
		if (status != Status.IN_TRADE) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_OPEN);
		}
		status = Status.SOLD;
		changeType = ChangeType.STATUS_CHANGED;
	}

	public void cancel() {
		if (status == Status.SOLD) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_OPEN);
		}
		status = Status.CANCELED;
		closedAt = LocalDateTime.now();
		changeType = ChangeType.STATUS_CHANGED;
	}

	public boolean isNew() {
		return auctionId == null;
	}

	public List<Object> pullEvents() {
		List<Object> pulled = new ArrayList<>(events);
		events.clear();
		return pulled;
	}

	public void attachWinningBid(Bid winningBid) {
		this.winningBid = winningBid;
		if (winningBid != null) {
			this.winningBidId = winningBid.getBidId();
			this.currentPrice = winningBid.getBidPrice();
		}
	}

	public void assignPendingBidId(Long bidId) {
		if (pendingBid == null) {
			return;
		}
		pendingBid.setBidId(bidId);
		winningBidId = bidId;
		winningBid = pendingBid;
		if (changeType == ChangeType.BUY_NOW) {
			lostExceptBidId = bidId;
		}
	}

	public void markChangesPersisted() {
		pendingBid = null;
		previousWinningBidId = null;
		previousWinningBidderId = null;
		previousWinningBidPrice = null;
		lostExceptBidId = null;
		changeType = ChangeType.NONE;
	}

	private void validateBidder(Long bidderId, Long sellerId) {
		if (bidderId != null && bidderId.equals(sellerId)) {
			throw new BusinessException(ErrorCode.AUCTION_OWNER_BID_FORBIDDEN);
		}
	}

	private void validateOpen(LocalDateTime now) {
		if (status != Status.OPEN || !now.isBefore(endAt)) {
			throw new BusinessException(ErrorCode.AUCTION_NOT_OPEN);
		}
	}

	private void validateBidPrice(Money bidPrice) {
		Money current = Money.of(currentPrice);
		if (!bidPrice.isGreaterThan(current)
			|| bidPrice.differenceFrom(current) < bidUnit
			|| bidPrice.amount() % bidUnit != 0) {
			throw new BusinessException(ErrorCode.BID_PRICE_INVALID);
		}
	}

	private void extendIfClosingSoon(LocalDateTime now) {
		if (status != Status.OPEN) {
			return;
		}
		if (now.isBefore(endAt.minus(SOFT_CLOSE_WINDOW))) {
			return;
		}
		LocalDateTime newEndAt = now.plus(SOFT_CLOSE_WINDOW);
		if (!newEndAt.isAfter(endAt)) {
			return;
		}
		endAt = newEndAt;
		events.add(new AuctionExtended(auctionId, postId, endAt));
	}

	private int safeBidCount() {
		return bidCount == null ? 0 : bidCount;
	}

	public Bid getPendingBid() {
		return pendingBid;
	}

	public Long getPreviousWinningBidId() {
		return previousWinningBidId;
	}

	public Long getLostExceptBidId() {
		return lostExceptBidId;
	}

	public Long getPreviousWinningBidderId() {
		return previousWinningBidderId;
	}

	public Long getPreviousWinningBidPrice() {
		return previousWinningBidPrice;
	}

	public ChangeType getChangeType() {
		return changeType;
	}

	public Long requireBuyNowPrice() {
		if (buyNowPrice == null) {
			throw new BusinessException(ErrorCode.BUY_NOW_NOT_ALLOWED);
		}
		return buyNowPrice;
	}

	public Long getAuctionId() {
		return auctionId;
	}

	public void setAuctionId(Long auctionId) {
		this.auctionId = auctionId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public Long getStartPrice() {
		return startPrice;
	}

	public void setStartPrice(Long startPrice) {
		this.startPrice = startPrice;
	}

	public Long getCurrentPrice() {
		return currentPrice;
	}

	public void setCurrentPrice(Long currentPrice) {
		this.currentPrice = currentPrice;
	}

	public Long getBuyNowPrice() {
		return buyNowPrice;
	}

	public void setBuyNowPrice(Long buyNowPrice) {
		this.buyNowPrice = buyNowPrice;
	}

	public Long getBidUnit() {
		return bidUnit;
	}

	public void setBidUnit(Long bidUnit) {
		this.bidUnit = bidUnit;
	}

	public LocalDateTime getStartAt() {
		return startAt;
	}

	public void setStartAt(LocalDateTime startAt) {
		this.startAt = startAt;
	}

	public LocalDateTime getEndAt() {
		return endAt;
	}

	public void setEndAt(LocalDateTime endAt) {
		this.endAt = endAt;
	}

	public LocalDateTime getClosedAt() {
		return closedAt;
	}

	public void setClosedAt(LocalDateTime closedAt) {
		this.closedAt = closedAt;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public Long getWinningBidId() {
		return winningBidId;
	}

	public Long getWinningBidderId() {
		return winningBid == null ? null : winningBid.getMemberId();
	}

	public void setWinningBidId(Long winningBidId) {
		this.winningBidId = winningBidId;
	}

	public Integer getBidCount() {
		return bidCount;
	}

	public void setBidCount(Integer bidCount) {
		this.bidCount = bidCount;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum Status {
		OPEN,
		RESERVED,
		IN_TRADE,
		SOLD,
		FAILED,
		CANCELED
	}

	public enum ChangeType {
		NONE,
		BID_PLACED,
		BUY_NOW,
		CLOSED,
		STATUS_CHANGED
	}
}
