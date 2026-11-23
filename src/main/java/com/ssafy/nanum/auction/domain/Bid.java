package com.ssafy.nanum.auction.domain;

import com.ssafy.nanum.global.common.Money;
import java.time.LocalDateTime;

public class Bid {

	private Long bidId;
	private Long auctionId;
	private Long memberId;
	private Long bidPrice;
	private Status status;
	private LocalDateTime createdAt;

	public Bid() {
	}

	public static Bid winning(Long auctionId, Long memberId, Money bidPrice) {
		return create(auctionId, memberId, bidPrice, Status.WINNING);
	}

	public static Bid won(Long auctionId, Long memberId, Money bidPrice) {
		return create(auctionId, memberId, bidPrice, Status.WON);
	}

	private static Bid create(Long auctionId, Long memberId, Money bidPrice, Status status) {
		Bid bid = new Bid();
		bid.auctionId = auctionId;
		bid.memberId = memberId;
		bid.bidPrice = bidPrice.amount();
		bid.status = status;
		return bid;
	}

	public Long getBidId() {
		return bidId;
	}

	public void setBidId(Long bidId) {
		this.bidId = bidId;
	}

	public Long getAuctionId() {
		return auctionId;
	}

	public void setAuctionId(Long auctionId) {
		this.auctionId = auctionId;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public Long getBidPrice() {
		return bidPrice;
	}

	public void setBidPrice(Long bidPrice) {
		this.bidPrice = bidPrice;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public enum Status {
		WINNING,
		OUTBID,
		WON,
		LOST,
		CANCELED
	}
}
