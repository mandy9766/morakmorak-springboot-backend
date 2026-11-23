package com.ssafy.nanum.notification.event;

import com.ssafy.nanum.chat.event.ChatMessageSent;
import com.ssafy.nanum.donation.domain.event.CandidateApplied;
import com.ssafy.nanum.donation.domain.event.CandidateSelected;
import com.ssafy.nanum.notification.service.NotificationService;
import com.ssafy.nanum.temperature.event.ThanksMessageSent;
import com.ssafy.nanum.trade.domain.event.TradeCanceled;
import com.ssafy.nanum.trade.domain.event.TradeCompleted;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationEventListener {

	private final NotificationService notificationService;

	public NotificationEventListener(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(CandidateSelected event) {
		notificationService.notifyDonationSelected(event.selectedMemberId(), event.postId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(CandidateApplied event) {
		notificationService.notifyDonationApplied(event.ownerId(), event.postId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(TradeCompleted event) {
		if (!"AUCTION".equals(event.tradeType())) {
			return;
		}
		notificationService.notifyPaymentCompleted(event.receiverId(), event.postId());
		notificationService.notifySettlementCompleted(event.providerId(), event.postId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(TradeCanceled event) {
		notificationService.notifyTradeCanceled(event.providerId(), event.postId());
		notificationService.notifyTradeCanceled(event.receiverId(), event.postId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(ChatMessageSent event) {
		notificationService.notifyChatNewMessage(event.receiverId(), event.chatRoomId(), event.preview());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(ThanksMessageSent event) {
		notificationService.notifyThanksMessageReceived(event.receiverId(), event.tradeId(), event.preview());
	}
}
