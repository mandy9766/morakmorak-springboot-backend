package com.ssafy.nanum.chat.event;

import com.ssafy.nanum.chat.service.ChatRoomService;
import com.ssafy.nanum.donation.domain.event.CandidateSelected;
import com.ssafy.nanum.trade.domain.event.TradeCanceled;
import com.ssafy.nanum.trade.domain.event.TradeCompleted;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ChatEventListener {

	private final ChatRoomService chatRoomService;

	public ChatEventListener(ChatRoomService chatRoomService) {
		this.chatRoomService = chatRoomService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(CandidateSelected event) {
		chatRoomService.addDonationSelectedSystemMessage(event.postId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(TradeCompleted event) {
		chatRoomService.completeForTrade(event.tradeId());
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(TradeCanceled event) {
		chatRoomService.cancelForTrade(event.tradeId());
	}
}
