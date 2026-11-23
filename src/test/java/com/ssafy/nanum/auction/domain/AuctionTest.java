package com.ssafy.nanum.auction.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.nanum.auction.domain.event.AuctionFailed;
import com.ssafy.nanum.auction.domain.event.AuctionExtended;
import com.ssafy.nanum.auction.domain.event.AuctionWon;
import com.ssafy.nanum.auction.domain.event.BidOutbid;
import com.ssafy.nanum.auction.domain.event.BidPlaced;
import com.ssafy.nanum.global.common.Money;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class AuctionTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 11, 12, 0);

	@Test
	void placeBid_R10_R11_updatesCurrentPriceAndSinglePendingWinningBid() {
		Auction auction = openAuction();

		auction.placeBid(2L, Money.of(1_100), 1L, NOW);

		assertThat(auction.getCurrentPrice()).isEqualTo(1_100);
		assertThat(auction.getBidCount()).isEqualTo(1);
		assertThat(auction.getPendingBid().getStatus()).isEqualTo(Bid.Status.WINNING);
		assertThat(auction.pullEvents()).hasAtLeastOneElementOfType(BidPlaced.class);
	}

	@Test
	void placeBid_R10_R11_rejectsLowOrNonUnitPrice() {
		Auction auction = openAuction();

		assertThatThrownBy(() -> auction.placeBid(2L, Money.of(1_050), 1L, NOW))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.BID_PRICE_INVALID);
	}

	@Test
	void placeBid_doesNotExtendWhenMoreThanSixtySecondsRemain() {
		Auction auction = openAuctionEndingAt(NOW.plusSeconds(90));

		auction.placeBid(2L, Money.of(1_100), 1L, NOW);

		assertThat(auction.getEndAt()).isEqualTo(NOW.plusSeconds(90));
		assertThat(auction.pullEvents()).doesNotHaveAnyElementsOfTypes(AuctionExtended.class);
	}

	@Test
	void placeBid_extendsToNowPlusSixtySecondsWhenClosingSoon() {
		Auction auction = openAuctionEndingAt(NOW.plusSeconds(30));

		auction.placeBid(2L, Money.of(1_100), 1L, NOW);

		assertThat(auction.getEndAt()).isEqualTo(NOW.plusSeconds(60));
		assertThat(auction.pullEvents()).hasAtLeastOneElementOfType(AuctionExtended.class);
	}

	@Test
	void placeBid_extendsAgainMonotonicallyForAnotherClosingBid() {
		Auction auction = openAuctionEndingAt(NOW.plusSeconds(30));
		auction.placeBid(2L, Money.of(1_100), 1L, NOW);
		LocalDateTime firstEndAt = auction.getEndAt();
		auction.assignPendingBidId(31L);
		auction.markChangesPersisted();

		auction.placeBid(3L, Money.of(1_300), 1L, NOW.plusSeconds(30));

		assertThat(auction.getEndAt()).isEqualTo(NOW.plusSeconds(90));
		assertThat(auction.getEndAt()).isAfter(firstEndAt);
	}

	@Test
	void placeBid_doesNotExtendRejectedBid() {
		Auction auction = openAuctionEndingAt(NOW.plusSeconds(30));

		assertThatThrownBy(() -> auction.placeBid(2L, Money.of(1_050), 1L, NOW))
			.isInstanceOf(BusinessException.class);

		assertThat(auction.getEndAt()).isEqualTo(NOW.plusSeconds(30));
		assertThat(auction.pullEvents()).isEmpty();
	}

	@Test
	void placeBid_R12_rejectsSellerBid() {
		Auction auction = openAuction();

		assertThatThrownBy(() -> auction.placeBid(1L, Money.of(1_100), 1L, NOW))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.AUCTION_OWNER_BID_FORBIDDEN);
	}

	@Test
	void placeBid_R13_R18_rejectsAfterEndAt() {
		Auction auction = openAuction();

		assertThatThrownBy(() -> auction.placeBid(2L, Money.of(1_100), 1L, NOW.plusDays(2)))
			.isInstanceOf(BusinessException.class)
			.extracting("errorCode")
			.isEqualTo(ErrorCode.AUCTION_NOT_OPEN);
	}

	@Test
	void buyNow_R19_reservesAuctionAndOutbidsPreviousWinningBid() {
		Auction auction = openAuction();
		auction.attachWinningBid(winningBid());

		auction.buyNow(3L, 1L, NOW);

		assertThat(auction.getStatus()).isEqualTo(Auction.Status.RESERVED);
		assertThat(auction.getCurrentPrice()).isEqualTo(5_000);
		assertThat(auction.getPendingBid().getStatus()).isEqualTo(Bid.Status.WON);
		assertThat(auction.pullEvents()).hasAtLeastOneElementOfType(BidOutbid.class);
	}

	@Test
	void close_R15_R16_marksWonOrFailed() {
		Auction wonAuction = openAuction();
		wonAuction.attachWinningBid(winningBid());
		wonAuction.close(NOW.plusDays(2));

		Auction failedAuction = openAuction();
		failedAuction.close(NOW.plusDays(2));

		assertThat(wonAuction.getStatus()).isEqualTo(Auction.Status.RESERVED);
		assertThat(wonAuction.pullEvents()).hasAtLeastOneElementOfType(AuctionWon.class);
		assertThat(failedAuction.getStatus()).isEqualTo(Auction.Status.FAILED);
		assertThat(failedAuction.pullEvents()).hasAtLeastOneElementOfType(AuctionFailed.class);
	}

	private Auction openAuction() {
		return openAuctionEndingAt(NOW.plusDays(1));
	}

	private Auction openAuctionEndingAt(LocalDateTime endAt) {
		Auction auction = Auction.open(10L, Money.of(1_000), Money.of(5_000),
			new AuctionPeriod(NOW.minusHours(1), endAt));
		auction.setAuctionId(20L);
		return auction;
	}

	private Bid winningBid() {
		Bid bid = Bid.winning(20L, 2L, Money.of(1_500));
		bid.setBidId(30L);
		return bid;
	}
}
