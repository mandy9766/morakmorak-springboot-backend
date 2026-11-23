package com.ssafy.nanum.payment.application;

import com.ssafy.nanum.trade.domain.event.TradeCanceled;
import com.ssafy.nanum.wallet.service.WalletService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** W-A 이후 경매 거래 취소 환불은 PG가 아니라 지갑 held 포인트 해제로 처리한다. */
@Component
public class PaymentEventListener {

	private final WalletService walletService;

	public PaymentEventListener(WalletService walletService) {
		this.walletService = walletService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void handle(TradeCanceled event) {
		if (!"AUCTION".equals(event.tradeType())) {
			return;
		}
		walletService.release(event.receiverId(), event.finalPrice(), "TRADE", event.tradeId());
	}
}
