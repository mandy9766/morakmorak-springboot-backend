package com.ssafy.nanum.auction.application;

import com.ssafy.nanum.auction.domain.event.BidOutbid;
import com.ssafy.nanum.auction.domain.event.BidPlaced;
import com.ssafy.nanum.auction.domain.event.AuctionExtended;
import com.ssafy.nanum.auction.domain.event.AuctionWon;
import com.ssafy.nanum.auction.domain.event.BuyNowConfirmed;
import com.ssafy.nanum.auction.dto.AuctionBidBroadcast;
import com.ssafy.nanum.auction.dto.AuctionExtendedBroadcast;
import com.ssafy.nanum.notification.service.NotificationService;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AuctionEventListener {

	private final NotificationService notificationService;
	private final SimpMessagingTemplate messagingTemplate;
	private final AuctionService auctionService;

	public AuctionEventListener(
		NotificationService notificationService,
		SimpMessagingTemplate messagingTemplate,
		AuctionService auctionService
	) {
		this.notificationService = notificationService;
		this.messagingTemplate = messagingTemplate;
		this.auctionService = auctionService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(BidPlaced event) {
		long bidderCount = auctionService.countDistinctBidders(event.auctionId());
		messagingTemplate.convertAndSend(
			"/topic/auction/" + event.auctionId(),
			new AuctionBidBroadcast(event.auctionId(), event.postId(), event.bidPrice(), "BID_PLACED", bidderCount)
		);
		notificationService.notifyBidPlaced(event.sellerId(), event.postId(), event.bidPrice());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(BidOutbid event) {
		if (event.outbidMemberId() != null) {
			notificationService.notifyBidOutbid(event.outbidMemberId(), event.postId());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(BuyNowConfirmed event) {
		long bidderCount = auctionService.countDistinctBidders(event.auctionId());
		messagingTemplate.convertAndSend(
			"/topic/auction/" + event.auctionId(),
			new AuctionBidBroadcast(event.auctionId(), event.postId(), event.buyNowPrice(), "BUY_NOW_CONFIRMED", bidderCount)
		);
		notificationService.notifyBuyNowConfirmed(event.sellerId(), event.postId());
		notificationService.notifyBuyNowConfirmed(event.buyerId(), event.postId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(AuctionWon event) {
		if (event.winnerId() != null) {
			notificationService.notifyAuctionWon(event.winnerId(), event.postId());
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(AuctionExtended event) {
		messagingTemplate.convertAndSend(
			"/topic/auction/" + event.auctionId(),
			new AuctionExtendedBroadcast(event.auctionId(), event.postId(), event.newEndAt(), "AUCTION_EXTENDED")
		);
		for (Long bidderId : auctionService.listDistinctBidderIds(event.auctionId())) {
			notificationService.notifyAuctionExtended(bidderId, event.postId(), event.newEndAt());
		}
	}
}
