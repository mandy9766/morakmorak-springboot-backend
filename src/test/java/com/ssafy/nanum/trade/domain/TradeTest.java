package com.ssafy.nanum.trade.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.trade.domain.event.TradeCanceled;
import com.ssafy.nanum.trade.domain.event.TradeCompleted;
import org.junit.jupiter.api.Test;

class TradeTest {

	@Test
	void donationTradeStartsInTradeWithDonationCandidateOnly() {
		Trade trade = Trade.forDonation(1L, 10L, 100L, 200L);

		assertThat(trade.getStatus()).isEqualTo(Trade.Status.IN_TRADE);
		assertThat(trade.getTradeType()).isEqualTo(Trade.TradeType.DONATION);
		assertThat(trade.getDonationCandidateId()).isEqualTo(10L);
		assertThat(trade.getAuctionId()).isNull();
		assertThat(trade.getFinalPrice()).isZero();
	}

	@Test
	void auctionTradeStartsInTradeWithAuctionOnlyAndMoneyPrice() {
		Trade trade = Trade.forAuction(1L, 20L, 100L, 200L, 3_000L);

		assertThat(trade.getStatus()).isEqualTo(Trade.Status.IN_TRADE);
		assertThat(trade.getTradeType()).isEqualTo(Trade.TradeType.AUCTION);
		assertThat(trade.getAuctionId()).isEqualTo(20L);
		assertThat(trade.getDonationCandidateId()).isNull();
		assertThat(trade.getFinalPriceMoney().amount()).isEqualTo(3_000L);
	}

	@Test
	void participantsMustBeDifferent() {
		assertThatThrownBy(() -> Trade.forDonation(1L, 10L, 100L, 100L))
			.isInstanceOf(BusinessException.class);
	}

	@Test
	void completeDonationRequiresReceiverAndPublishesCompleted() {
		Trade trade = Trade.forDonation(1L, 10L, 100L, 200L);
		trade.setTradeId(30L);

		assertThatThrownBy(() -> trade.completeByDonation(100L))
			.isInstanceOf(BusinessException.class);

		trade.completeByDonation(200L);

		assertThat(trade.getStatus()).isEqualTo(Trade.Status.COMPLETED);
		assertThat(trade.pullEvents()).hasExactlyElementsOfTypes(TradeCompleted.class);
	}

	@Test
	void completeAuctionRequiresReceiver() {
		Trade trade = Trade.forAuction(1L, 20L, 100L, 200L, 3_000L);

		assertThatThrownBy(() -> trade.completeByBuyer(100L))
			.isInstanceOf(BusinessException.class);

		trade.completeByBuyer(200L);

		assertThat(trade.getStatus()).isEqualTo(Trade.Status.COMPLETED);
	}

	@Test
	void cancelRequiresParticipantAndPublishesCanceled() {
		Trade trade = Trade.forAuction(1L, 20L, 100L, 200L, 3_000L);
		trade.setTradeId(30L);
		Cancellation cancellation = new Cancellation(Cancellation.Reason.MUTUAL_AGREEMENT, "agreed");

		assertThatThrownBy(() -> trade.cancel(300L, cancellation))
			.isInstanceOf(BusinessException.class);

		trade.cancel(100L, cancellation);

		assertThat(trade.getStatus()).isEqualTo(Trade.Status.CANCELED);
		assertThat(trade.getCanceledReason()).isEqualTo("MUTUAL_AGREEMENT");
		assertThat(trade.getCanceledDetail()).isEqualTo("agreed");
		assertThat(trade.pullEvents()).hasExactlyElementsOfTypes(TradeCanceled.class);
	}
}
