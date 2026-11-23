package com.ssafy.nanum.trade.domain;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import com.ssafy.nanum.global.common.Money;
import com.ssafy.nanum.trade.domain.event.TradeCanceled;
import com.ssafy.nanum.trade.domain.event.TradeCompleted;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 거래 애그리거트 루트 (내부 엔티티 없음). 나눔·경매 공통 상태 머신 (DDD §7.3).
 * 상태 전이는 [CLAUDE.md §8 Trade] 참조.
 */
public class Trade {

	private Long tradeId;
	private Long postId;
	private Long auctionId;
	private Long donationCandidateId;
	private Long providerId;
	private Long receiverId;
	private TradeType tradeType;
	private Status status;
	private Long finalPrice;
	private String canceledReason;
	private String canceledDetail;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private LocalDateTime completedAt;
	private LocalDateTime canceledAt;

	private final transient List<Object> events = new ArrayList<>();

	public Trade() {
	}

	/** 나눔 거래 생성 — 신청자 선택 시점에 곧바로 IN_TRADE 로 시작 (DDD §7.3, §3.4). */
	public static Trade forDonation(Long postId, Long donationCandidateId, Long providerId, Long receiverId) {
		TradeParticipants participants = new TradeParticipants(providerId, receiverId);
		Trade trade = new Trade();
		trade.postId = postId;
		trade.donationCandidateId = donationCandidateId;
		trade.providerId = participants.providerId();
		trade.receiverId = participants.receiverId();
		trade.tradeType = TradeType.DONATION;
		trade.status = Status.IN_TRADE;
		trade.finalPrice = Money.ZERO.amount();
		trade.validateContext();
		return trade;
	}

	/** 경매 거래 생성 — 즉시구매/낙찰 시점에 곧바로 IN_TRADE 로 시작 (DDD §7.3, §4.3). */
	public static Trade forAuction(Long postId, Long auctionId, Long providerId, Long receiverId, Long finalPrice) {
		return forAuction(postId, auctionId, providerId, receiverId, Money.of(requireAmount(finalPrice)));
	}

	public static Trade forAuction(Long postId, Long auctionId, Long providerId, Long receiverId, Money finalPrice) {
		TradeParticipants participants = new TradeParticipants(providerId, receiverId);
		if (finalPrice == null) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		Trade trade = new Trade();
		trade.postId = postId;
		trade.auctionId = auctionId;
		trade.providerId = participants.providerId();
		trade.receiverId = participants.receiverId();
		trade.tradeType = TradeType.AUCTION;
		trade.status = Status.IN_TRADE;
		trade.finalPrice = finalPrice.amount();
		trade.validateContext();
		return trade;
	}

	/** 나눔 거래 완료 — 받는 사람(receiver)만 호출 가능. IN_TRADE → COMPLETED. */
	public void completeByDonation(Long callerId) {
		validateContext();
		validateInTrade();
		if (tradeType != TradeType.DONATION) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		if (!receiverId.equals(callerId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		complete();
	}

	public void completeByBuyer(Long callerId) {
		validateContext();
		validateInTrade();
		if (tradeType != TradeType.AUCTION) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		if (!receiverId.equals(callerId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		complete();
	}

	public void cancel(Long callerId, Cancellation cancellation) {
		validateContext();
		validateInTrade();
		if (!providerId.equals(callerId) && !receiverId.equals(callerId)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		if (cancellation == null) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		status = Status.CANCELED;
		canceledReason = cancellation.reason().name();
		canceledDetail = cancellation.detail();
		canceledAt = LocalDateTime.now();
		events.add(new TradeCanceled(tradeId, postId, providerId, receiverId, tradeType.name(), canceledReason, finalPrice));
	}

	public boolean isNew() {
		return tradeId == null;
	}

	public List<Object> pullEvents() {
		List<Object> pulled = new ArrayList<>(events);
		events.clear();
		return pulled;
	}

	public boolean isCanceled() {
		return status == Status.CANCELED;
	}

	public Money getFinalPriceMoney() {
		return Money.of(requireAmount(finalPrice));
	}

	private void complete() {
		status = Status.COMPLETED;
		completedAt = LocalDateTime.now();
		events.add(new TradeCompleted(tradeId, postId, providerId, receiverId, tradeType.name(), finalPrice));
	}

	private void validateInTrade() {
		if (status != Status.IN_TRADE) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
	}

	private void validateContext() {
		if (tradeType == null || postId == null) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		new TradeParticipants(providerId, receiverId);
		Money.of(requireAmount(finalPrice));
		if (tradeType == TradeType.DONATION) {
			if (donationCandidateId == null || auctionId != null || finalPrice != 0L) {
				throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
			}
			return;
		}
		if (auctionId == null || donationCandidateId != null) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
	}

	private static long requireAmount(Long amount) {
		if (amount == null) {
			throw new BusinessException(ErrorCode.TRADE_INVALID_STATE);
		}
		return amount;
	}

	public Long getTradeId() {
		return tradeId;
	}

	public void setTradeId(Long tradeId) {
		this.tradeId = tradeId;
	}

	public Long getPostId() {
		return postId;
	}

	public void setPostId(Long postId) {
		this.postId = postId;
	}

	public Long getAuctionId() {
		return auctionId;
	}

	public void setAuctionId(Long auctionId) {
		this.auctionId = auctionId;
	}

	public Long getDonationCandidateId() {
		return donationCandidateId;
	}

	public void setDonationCandidateId(Long donationCandidateId) {
		this.donationCandidateId = donationCandidateId;
	}

	public Long getProviderId() {
		return providerId;
	}

	public void setProviderId(Long providerId) {
		this.providerId = providerId;
	}

	public Long getReceiverId() {
		return receiverId;
	}

	public void setReceiverId(Long receiverId) {
		this.receiverId = receiverId;
	}

	public TradeType getTradeType() {
		return tradeType;
	}

	public void setTradeType(TradeType tradeType) {
		this.tradeType = tradeType;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public Long getFinalPrice() {
		return finalPrice;
	}

	public void setFinalPrice(Long finalPrice) {
		this.finalPrice = finalPrice;
	}

	public String getCanceledReason() {
		return canceledReason;
	}

	public void setCanceledReason(String canceledReason) {
		this.canceledReason = canceledReason;
	}

	public String getCanceledDetail() {
		return canceledDetail;
	}

	public void setCanceledDetail(String canceledDetail) {
		this.canceledDetail = canceledDetail;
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

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

	public LocalDateTime getCanceledAt() {
		return canceledAt;
	}

	public void setCanceledAt(LocalDateTime canceledAt) {
		this.canceledAt = canceledAt;
	}

	public enum TradeType {
		DONATION,
		AUCTION
	}

	public enum Status {
		CREATED,
		IN_TRADE,
		COMPLETED,
		CANCELED
	}
}
