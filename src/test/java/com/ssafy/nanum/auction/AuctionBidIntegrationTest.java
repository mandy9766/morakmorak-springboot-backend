package com.ssafy.nanum.auction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuctionBidIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final AuctionService auctionService;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JwtProvider jwtProvider;
	private final JdbcTemplate jdbcTemplate;
	private final List<Long> createdPostIds = new ArrayList<>();

	@Autowired
	AuctionBidIntegrationTest(
		MockMvc mockMvc,
		ObjectMapper objectMapper,
		AuctionService auctionService,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JwtProvider jwtProvider,
		JdbcTemplate jdbcTemplate
	) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.auctionService = auctionService;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.jdbcTemplate = jdbcTemplate;
	}

	@AfterEach
	void cleanUpCreatedAuctionPosts() {
		for (Long postId : createdPostIds) {
			jdbcTemplate.update("UPDATE post SET status = 'DELETED' WHERE post_id = ?", postId);
		}
		createdPostIds.clear();
	}

	@Test
	void listBidsReturnsLatestFirst() throws Exception {
		String sellerToken = accessToken("history-seller");
		String bidderToken = accessToken("history-bidder");
		String nextBidderToken = accessToken("history-next-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);

		chargeWallet(bidderToken, 10_000L);
		chargeWallet(nextBidderToken, 10_000L);
		requestBid(auctionId, bidderToken, 1_100L)
			.andExpect(status().isOk());
		requestBid(auctionId, nextBidderToken, 1_300L)
			.andExpect(status().isOk());

		listBids(auctionId, bidderToken, 0, 10)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(2))
			.andExpect(jsonPath("$.content[0].bidPrice").value(1_300))
			.andExpect(jsonPath("$.content[0].status").value("WINNING"))
			.andExpect(jsonPath("$.content[1].bidPrice").value(1_100))
			.andExpect(jsonPath("$.content[1].status").value("OUTBID"));

		mockMvc.perform(get("/api/wallet/me/ledger")
				.header("Authorization", bearer(bidderToken)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].type").value("RELEASE"))
			.andExpect(jsonPath("$.content[0].signedAmount").value(1_100))
			.andExpect(jsonPath("$.content[0].direction").value("IN"))
			.andExpect(jsonPath("$.content[1].type").value("HOLD"))
			.andExpect(jsonPath("$.content[1].signedAmount").value(-1_100))
			.andExpect(jsonPath("$.content[1].direction").value("OUT"));
	}

	@Test
	void concurrentBidConfirmKeepsSingleWinningAndOutbidConsistency() throws Exception {
		String sellerToken = accessToken("concurrent-seller");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		int threadCount = 6;
		List<PreparedBid> preparedBids = new ArrayList<>();

		for (int index = 0; index < threadCount; index++) {
			String bidderToken = accessToken("concurrent-bidder-" + index);
			long bidPrice = 1_100L + (index * 100L);
			chargeWallet(bidderToken, 10_000L);
			preparedBids.add(new PreparedBid(bidderToken, bidPrice));
		}

		ExecutorService executor = Executors.newFixedThreadPool(threadCount);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> futures = new ArrayList<>();
		for (PreparedBid preparedBid : preparedBids) {
			futures.add(executor.submit(() -> {
				start.await(3, TimeUnit.SECONDS);
				return requestBid(auctionId, preparedBid.token(), preparedBid.bidPrice()).andReturnStatus();
			}));
		}
		start.countDown();
		for (Future<Integer> future : futures) {
			future.get(10, TimeUnit.SECONDS);
		}
		executor.shutdown();

		Integer winningCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM bid WHERE auction_id = ? AND status = 'WINNING'",
			Integer.class,
			auctionId
		);
		Integer invalidLosingCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM bid WHERE auction_id = ? AND status NOT IN ('WINNING', 'OUTBID')",
			Integer.class,
			auctionId
		);
		Integer unreleasedOutbidWalletCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM bid b
			JOIN wallet w ON w.member_id = b.member_id
			WHERE b.auction_id = ?
			  AND b.status = 'OUTBID'
			  AND w.held <> 0
			""",
			Integer.class,
			auctionId
		);
		Map<String, Object> auction = jdbcTemplate.queryForMap(
			"SELECT current_price, winning_bid_id FROM auction WHERE auction_id = ?",
			auctionId
		);
		Map<String, Object> winningBid = jdbcTemplate.queryForMap(
			"SELECT bid_id, bid_price FROM bid WHERE auction_id = ? AND status = 'WINNING'",
			auctionId
		);

		assertThat(winningCount).isEqualTo(1);
		assertThat(invalidLosingCount).isZero();
		assertThat(unreleasedOutbidWalletCount).isZero();
		assertThat(auction.get("winning_bid_id")).isEqualTo(winningBid.get("bid_id"));
		assertThat(auction.get("current_price")).isEqualTo(winningBid.get("bid_price"));
	}

	@Test
	void bidAfterAuctionClosedBySchedulerIsRejectedAsNotOpen() throws Exception {
		String sellerToken = accessToken("race-seller");
		String bidderToken = accessToken("race-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		jdbcTemplate.update("UPDATE auction SET end_at = ? WHERE auction_id = ?", LocalDateTime.now().minusMinutes(1), auctionId);

		auctionService.closeEndedAuction(auctionId);

		requestBid(auctionId, bidderToken, 1_100L)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("AUCTION_NOT_OPEN"));
	}

	@Test
	void closingSoonBidExtendsAuctionEndAtPersistsAndNotifiesBidders() throws Exception {
		String sellerToken = accessToken("soft-close-seller");
		TestMember bidder = accessMember("soft-close-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		LocalDateTime originalEndAt = LocalDateTime.now().plusSeconds(30).truncatedTo(ChronoUnit.SECONDS);
		jdbcTemplate.update("UPDATE auction SET end_at = ? WHERE auction_id = ?", originalEndAt, auctionId);
		chargeWallet(bidder.token(), 10_000L);

		LocalDateTime requestStartedAt = LocalDateTime.now();
		requestBid(auctionId, bidder.token(), 1_100L)
			.andExpect(status().isOk());

		LocalDateTime extendedEndAt = jdbcTemplate.queryForObject(
			"SELECT end_at FROM auction WHERE auction_id = ?",
			LocalDateTime.class,
			auctionId
		);
		Integer notificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'AUCTION_EXTENDED' AND target_post_id = ?",
			Integer.class,
			postId
		);
		List<Long> endedBeforeOriginalEnd = auctionService.findOpenEndedBefore(originalEndAt.plusSeconds(1));
		List<Long> endedAfterExtendedEnd = auctionService.findOpenEndedBefore(extendedEndAt.plusSeconds(1));

		assertThat(extendedEndAt).isAfter(originalEndAt);
		assertThat(extendedEndAt).isBetween(requestStartedAt.plusSeconds(55), requestStartedAt.plusSeconds(65));
		assertThat(notificationCount).isEqualTo(1);
		assertThat(endedBeforeOriginalEnd).doesNotContain(auctionId);
		assertThat(endedAfterExtendedEnd).contains(auctionId);
	}

	@Test
	void rejectedClosingSoonBidDoesNotExtendAuctionEndAt() throws Exception {
		String sellerToken = accessToken("soft-close-invalid-seller");
		String bidderToken = accessToken("soft-close-invalid-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		LocalDateTime originalEndAt = LocalDateTime.now().plusSeconds(30).truncatedTo(ChronoUnit.SECONDS);
		jdbcTemplate.update("UPDATE auction SET end_at = ? WHERE auction_id = ?", originalEndAt, auctionId);

		requestBid(auctionId, bidderToken, 1_050L)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("BID_PRICE_INVALID"));

		LocalDateTime currentEndAt = jdbcTemplate.queryForObject(
			"SELECT end_at FROM auction WHERE auction_id = ?",
			LocalDateTime.class,
			auctionId
		);
		Integer notificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'AUCTION_EXTENDED' AND target_post_id = ?",
			Integer.class,
			postId
		);

		assertThat(currentEndAt).isEqualTo(originalEndAt);
		assertThat(notificationCount).isZero();
	}

	@Test
	void closeEndedAuctionWithWinningBidCreatesTradeChatRoomAndKeepsHeldWallet() throws Exception {
		String sellerToken = accessToken("close-won-seller");
		TestMember bidder = accessMember("close-won-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);

		chargeWallet(bidder.token(), 10_000L);
		requestBid(auctionId, bidder.token(), 1_200L)
			.andExpect(status().isOk());
		jdbcTemplate.update("UPDATE auction SET end_at = ? WHERE auction_id = ?", LocalDateTime.now().minusMinutes(1), auctionId);

		auctionService.closeEndedAuction(auctionId);

		Map<String, Object> auction = jdbcTemplate.queryForMap(
			"SELECT status, current_price, winning_bid_id FROM auction WHERE auction_id = ?",
			auctionId
		);
		Map<String, Object> wonBid = jdbcTemplate.queryForMap(
			"SELECT bid_id, status FROM bid WHERE auction_id = ?",
			auctionId
		);
		Map<String, Object> trade = jdbcTemplate.queryForMap(
			"SELECT trade_id, status, final_price FROM trade WHERE auction_id = ?",
			auctionId
		);
		Map<String, Object> wallet = walletOf(bidder.memberId());
		Integer chatRoomCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM chat_room WHERE trade_id = ?",
			Integer.class,
			trade.get("trade_id")
		);
		Integer auctionWonNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'AUCTION_WON' AND target_post_id = ?",
			Integer.class,
			postId
		);

		String postStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);

		assertThat(auction.get("status")).isEqualTo("IN_TRADE");
		assertThat(postStatus).isEqualTo("RESERVED");
		assertThat(auction.get("current_price")).isEqualTo(1_200L);
		assertThat(auction.get("winning_bid_id")).isEqualTo(wonBid.get("bid_id"));
		assertThat(wonBid.get("status")).isEqualTo("WON");
		assertThat(trade.get("status")).isEqualTo("IN_TRADE");
		assertThat(trade.get("final_price")).isEqualTo(1_200L);
		assertThat(wallet.get("available")).isEqualTo(8_800L);
		assertThat(wallet.get("held")).isEqualTo(1_200L);
		assertThat(chatRoomCount).isEqualTo(1);
		assertThat(auctionWonNotificationCount).isEqualTo(1);
	}

	@Test
	void closeEndedAuctionWithoutBidMarksFailed() throws Exception {
		String sellerToken = accessToken("close-failed-seller");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		jdbcTemplate.update("UPDATE auction SET end_at = ? WHERE auction_id = ?", LocalDateTime.now().minusMinutes(1), auctionId);

		auctionService.closeEndedAuction(auctionId);

		String auctionStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM auction WHERE auction_id = ?",
			String.class,
			auctionId
		);
		Integer tradeCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM trade WHERE auction_id = ?",
			Integer.class,
			auctionId
		);

		assertThat(auctionStatus).isEqualTo("FAILED");
		assertThat(tradeCount).isZero();
	}

	@Test
	void myBidsTreatFailedAuctionAsLostEvenWhenBidStatusIsStaleWon() throws Exception {
		String sellerToken = accessToken("my-bids-failed-seller");
		TestMember bidder = accessMember("my-bids-failed-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		jdbcTemplate.update(
			"INSERT INTO bid (auction_id, member_id, bid_price, status) VALUES (?, ?, ?, 'WON')",
			auctionId,
			bidder.memberId(),
			1_200L
		);
		jdbcTemplate.update(
			"UPDATE auction SET status = 'FAILED', current_price = ?, end_at = ? WHERE auction_id = ?",
			1_200L,
			LocalDateTime.now().minusMinutes(1),
			auctionId
		);

		listMyBids(bidder.token(), null, 0, 10)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].auctionStatus").value("FAILED"))
			.andExpect(jsonPath("$.content[0].bidStatus").value("LOST"));

		listMyBids(bidder.token(), "LOST", 0, 10)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].bidStatus").value("LOST"));

		listMyBids(bidder.token(), "WON", 0, 10)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void buyNowCreatesWonBidHeldWalletTradeChatRoomAndReleasesPreviousWinner() throws Exception {
		String sellerToken = accessToken("buy-now-seller");
		TestMember bidder = accessMember("buy-now-bidder");
		TestMember buyer = accessMember("buy-now-buyer");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);

		chargeWallet(bidder.token(), 10_000L);
		chargeWallet(buyer.token(), 10_000L);
		requestBid(auctionId, bidder.token(), 1_100L)
			.andExpect(status().isOk());
		Long previousBidId = jdbcTemplate.queryForObject(
			"SELECT bid_id FROM bid WHERE auction_id = ? AND status = 'WINNING'",
			Long.class,
			auctionId
		);

		requestBuyNow(auctionId, buyer.token())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.currentPrice").value(5_000))
			.andExpect(jsonPath("$.bidCount").value(2))
			.andExpect(jsonPath("$.status").value("IN_TRADE"))
			.andExpect(jsonPath("$.tradeId").exists())
			.andExpect(jsonPath("$.chatRoomId").exists());

		Map<String, Object> auction = jdbcTemplate.queryForMap(
			"SELECT current_price, status FROM auction WHERE auction_id = ?",
			auctionId
		);
		Map<String, Object> wonBid = jdbcTemplate.queryForMap(
			"SELECT bid_id, status FROM bid WHERE auction_id = ? AND bid_price = 5000",
			auctionId
		);
		Map<String, Object> trade = jdbcTemplate.queryForMap(
			"SELECT trade_id, status, final_price FROM trade WHERE auction_id = ?",
			auctionId
		);
		String previousBidStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM bid WHERE bid_id = ?",
			String.class,
			previousBidId
		);
		Map<String, Object> previousWallet = walletOf(bidder.memberId());
		Map<String, Object> buyerWallet = walletOf(buyer.memberId());
		Integer chatRoomCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM chat_room WHERE trade_id = ?",
			Integer.class,
			trade.get("trade_id")
		);
		Integer buyNowNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'BUY_NOW_CONFIRMED' AND target_post_id = ?",
			Integer.class,
			postId
		);

		String postStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM post WHERE post_id = ?",
			String.class,
			postId
		);

		assertThat(auction.get("current_price")).isEqualTo(5_000L);
		assertThat(auction.get("status")).isEqualTo("IN_TRADE");
		assertThat(postStatus).isEqualTo("RESERVED");
		assertThat(wonBid.get("status")).isEqualTo("WON");
		assertThat(previousBidStatus).isEqualTo("LOST");
		assertThat(previousWallet.get("available")).isEqualTo(10_000L);
		assertThat(previousWallet.get("held")).isEqualTo(0L);
		assertThat(trade.get("status")).isEqualTo("IN_TRADE");
		assertThat(trade.get("final_price")).isEqualTo(5_000L);
		assertThat(buyerWallet.get("available")).isEqualTo(5_000L);
		assertThat(buyerWallet.get("held")).isEqualTo(5_000L);
		assertThat(chatRoomCount).isEqualTo(1);
		assertThat(buyNowNotificationCount).isEqualTo(2);
	}

	@Test
	void completeAuctionTradeSettlesPaymentCompletesPostAuctionChatAndNotifiesParticipants() throws Exception {
		String sellerToken = accessToken("complete-trade-seller");
		TestMember buyer = accessMember("complete-trade-buyer");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		chargeWallet(buyer.token(), 10_000L);
		JsonNode buyNow = requestBuyNow(auctionId, buyer.token())
			.andExpect(status().isOk())
			.andReturnJson();
		long tradeId = buyNow.get("tradeId").asLong();

		completeTrade(tradeId, buyer.token())
			.andExpect(status().isNoContent());

		Map<String, Object> trade = jdbcTemplate.queryForMap("SELECT status FROM trade WHERE trade_id = ?", tradeId);
		Map<String, Object> post = jdbcTemplate.queryForMap("SELECT status FROM post WHERE post_id = ?", postId);
		Map<String, Object> auction = jdbcTemplate.queryForMap("SELECT status FROM auction WHERE auction_id = ?", auctionId);
		Map<String, Object> chatRoom = jdbcTemplate.queryForMap("SELECT status, last_message_content FROM chat_room WHERE trade_id = ?", tradeId);
		Map<String, Object> buyerWallet = walletOf(buyer.memberId());
		Long sellerId = jdbcTemplate.queryForObject("SELECT member_id FROM post WHERE post_id = ?", Long.class, postId);
		Map<String, Object> sellerWallet = walletOf(sellerId);
		Integer temperatureHistoryCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM temperature_history WHERE trade_id = ? AND reason = 'TRADE_COMPLETED'",
			Integer.class,
			tradeId
		);
		Integer paymentCompletedCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'PAYMENT_COMPLETED' AND target_post_id = ?",
			Integer.class,
			postId
		);
		Integer settlementCompletedCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'SETTLEMENT_COMPLETED' AND target_post_id = ?",
			Integer.class,
			postId
		);

		assertThat(trade.get("status")).isEqualTo("COMPLETED");
		assertThat(buyerWallet.get("held")).isEqualTo(0L);
		assertThat(sellerWallet.get("available")).isEqualTo(5_000L);
		assertThat(post.get("status")).isEqualTo("COMPLETED");
		assertThat(auction.get("status")).isEqualTo("SOLD");
		assertThat(chatRoom.get("status")).isEqualTo("COMPLETED");
		assertThat(chatRoom.get("last_message_content")).isEqualTo("거래가 완료되었어요.");
		assertThat(temperatureHistoryCount).isEqualTo(2);
		assertThat(paymentCompletedCount).isEqualTo(1);
		assertThat(settlementCompletedCount).isEqualTo(1);
	}

	@Test
	void cancelAuctionTradeRefundsPaymentCancelsPostAuctionChatAndNotifiesParticipants() throws Exception {
		String sellerToken = accessToken("cancel-trade-seller");
		TestMember buyer = accessMember("cancel-trade-buyer");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);
		chargeWallet(buyer.token(), 10_000L);
		JsonNode buyNow = requestBuyNow(auctionId, buyer.token())
			.andExpect(status().isOk())
			.andReturnJson();
		long tradeId = buyNow.get("tradeId").asLong();

		cancelTrade(tradeId, sellerToken)
			.andExpect(status().isNoContent());

		Map<String, Object> trade = jdbcTemplate.queryForMap(
			"SELECT status, canceled_reason, canceled_detail FROM trade WHERE trade_id = ?",
			tradeId
		);
		Map<String, Object> buyerWallet = walletOf(buyer.memberId());
		Map<String, Object> post = jdbcTemplate.queryForMap("SELECT status FROM post WHERE post_id = ?", postId);
		Map<String, Object> auction = jdbcTemplate.queryForMap("SELECT status FROM auction WHERE auction_id = ?", auctionId);
		Map<String, Object> chatRoom = jdbcTemplate.queryForMap("SELECT status, last_message_content FROM chat_room WHERE trade_id = ?", tradeId);
		Integer tradeCanceledNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'TRADE_CANCELED' AND target_post_id = ?",
			Integer.class,
			postId
		);

		assertThat(trade.get("status")).isEqualTo("CANCELED");
		assertThat(trade.get("canceled_reason")).isEqualTo("SELLER_REQUESTED");
		assertThat(trade.get("canceled_detail")).isEqualTo("거래 취소 요청");
		assertThat(buyerWallet.get("available")).isEqualTo(10_000L);
		assertThat(buyerWallet.get("held")).isEqualTo(0L);
		assertThat(post.get("status")).isEqualTo("CANCELED");
		assertThat(auction.get("status")).isEqualTo("CANCELED");
		assertThat(chatRoom.get("status")).isEqualTo("CANCELED");
		assertThat(chatRoom.get("last_message_content")).isEqualTo("거래가 취소되었어요.");
		assertThat(tradeCanceledNotificationCount).isEqualTo(2);
	}

	@Test
	void buyNowRequestRejectsAuctionWithoutBuyNowPrice() throws Exception {
		String sellerToken = accessToken("buy-now-no-price-seller");
		String buyerToken = accessToken("buy-now-no-price-buyer");
		long postId = createAuctionPost(sellerToken, null);
		long auctionId = auctionId(postId);

		requestBuyNow(auctionId, buyerToken)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("BUY_NOW_NOT_ALLOWED"));
	}

	@Test
	void requestBidCreatesHeldWalletAndOutbidReleasesPreviousWallet() throws Exception {
		String sellerToken = accessToken("auction-seller");
		TestMember bidder = accessMember("auction-bidder");
		TestMember nextBidder = accessMember("auction-next-bidder");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);

		chargeWallet(bidder.token(), 10_000L);
		chargeWallet(nextBidder.token(), 10_000L);
		requestBid(auctionId, bidder.token(), 1_100L)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.currentPrice").value(1_100))
			.andExpect(jsonPath("$.bidCount").value(1));

		Long sellerId = jdbcTemplate.queryForObject("SELECT member_id FROM post WHERE post_id = ?", Long.class, postId);
		Map<String, Object> firstBid = jdbcTemplate.queryForMap("SELECT bid_id, status FROM bid WHERE auction_id = ?", auctionId);
		Map<String, Object> firstWallet = walletOf(bidder.memberId());
		Integer firstBidPlacedNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE member_id = ? AND type = 'BID_PLACED' AND target_post_id = ?",
			Integer.class,
			sellerId,
			postId
		);
		assertThat(firstBid.get("status")).isEqualTo("WINNING");
		assertThat(firstWallet.get("available")).isEqualTo(8_900L);
		assertThat(firstWallet.get("held")).isEqualTo(1_100L);
		assertThat(firstBidPlacedNotificationCount).isEqualTo(1);

		requestBid(auctionId, nextBidder.token(), 1_300L)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.currentPrice").value(1_300))
			.andExpect(jsonPath("$.bidCount").value(2));

		String firstBidStatus = jdbcTemplate.queryForObject(
			"SELECT status FROM bid WHERE bid_id = ?",
			String.class,
			firstBid.get("bid_id")
		);
		Map<String, Object> releasedFirstWallet = walletOf(bidder.memberId());
		Map<String, Object> nextWallet = walletOf(nextBidder.memberId());
		Integer outbidNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE type = 'BID_OUTBID' AND target_post_id = ?",
			Integer.class,
			postId
		);
		Integer bidPlacedNotificationCount = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM notification WHERE member_id = ? AND type = 'BID_PLACED' AND target_post_id = ?",
			Integer.class,
			sellerId,
			postId
		);

		assertThat(firstBidStatus).isEqualTo("OUTBID");
		assertThat(releasedFirstWallet.get("available")).isEqualTo(10_000L);
		assertThat(releasedFirstWallet.get("held")).isEqualTo(0L);
		assertThat(nextWallet.get("available")).isEqualTo(8_700L);
		assertThat(nextWallet.get("held")).isEqualTo(1_300L);
		assertThat(outbidNotificationCount).isEqualTo(1);
		assertThat(bidPlacedNotificationCount).isEqualTo(2);
	}

	@Test
	void requestBidRejectsSellerAndInvalidPrice() throws Exception {
		String sellerToken = accessToken("auction-seller-invalid");
		String bidderToken = accessToken("auction-bidder-invalid");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);

		requestBid(auctionId, sellerToken, 1_100L)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("AUCTION_OWNER_BID_FORBIDDEN"));

		requestBid(auctionId, bidderToken, 1_050L)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("BID_PRICE_INVALID"));
	}

	@Test
	void requestBidRejectsInsufficientBalance() throws Exception {
		String sellerToken = accessToken("auction-seller-balance-fail");
		String bidderToken = accessToken("auction-bidder-balance-fail");
		long postId = createAuctionPost(sellerToken);
		long auctionId = auctionId(postId);

		requestBid(auctionId, bidderToken, 1_100L)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));

		assertThat(countAuctionBids(auctionId)).isZero();
		assertThat(countAuctionPayments(auctionId)).isZero();
	}

	private ResultActionsJson requestBid(long auctionId, String token, long bidPrice) throws Exception {
		return new ResultActionsJson(mockMvc.perform(post("/api/auctions/{auctionId}/bids", auctionId)
			.header("Authorization", bearer(token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(objectMapper.writeValueAsBytes(Map.of("bidPrice", bidPrice)))));
	}

	private ResultActionsJson listBids(long auctionId, String token, int page, int size) throws Exception {
		return new ResultActionsJson(mockMvc.perform(get("/api/auctions/{auctionId}/bids", auctionId)
			.header("Authorization", bearer(token))
			.param("page", String.valueOf(page))
			.param("size", String.valueOf(size))));
	}

	private ResultActionsJson listMyBids(String token, String status, int page, int size) throws Exception {
		org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request = get("/api/members/me/bids")
			.header("Authorization", bearer(token))
			.param("page", String.valueOf(page))
			.param("size", String.valueOf(size));
		if (status != null) {
			request.param("status", status);
		}
		return new ResultActionsJson(mockMvc.perform(request));
	}

	private ResultActionsJson requestBuyNow(long auctionId, String token) throws Exception {
		return new ResultActionsJson(mockMvc.perform(post("/api/auctions/{auctionId}/buy-now", auctionId)
			.header("Authorization", bearer(token))));
	}

	private ResultActionsJson completeTrade(long tradeId, String token) throws Exception {
		return new ResultActionsJson(mockMvc.perform(patch("/api/trades/{tradeId}/complete", tradeId)
			.header("Authorization", bearer(token))));
	}

	private ResultActionsJson cancelTrade(long tradeId, String token) throws Exception {
		return new ResultActionsJson(mockMvc.perform(patch("/api/trades/{tradeId}/cancel", tradeId)
			.header("Authorization", bearer(token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(objectMapper.writeValueAsBytes(Map.of(
				"reason", "SELLER_REQUESTED",
				"detail", "거래 취소 요청"
			)))));
	}

	private long createAuctionPost(String token) throws Exception {
		return createAuctionPost(token, 5_000);
	}

	private long createAuctionPost(String token, Integer buyNowPrice) throws Exception {
		Map<String, Object> metadata = new java.util.HashMap<>();
		metadata.put("title", "경매 입찰 글");
		metadata.put("content", "경매 입찰 내용");
		metadata.put("tradeType", "AUCTION");
		metadata.put("category", "기타");
		metadata.put("location", "강남구");
		metadata.put("startPrice", 1_000);
		metadata.put("endAt", LocalDateTime.now().plusDays(1).toString());
		if (buyNowPrice != null) {
			metadata.put("buyNowPrice", buyNowPrice);
		}
		String response = mockMvc.perform(multipart("/api/posts")
				.file(metadata(metadata))
				.file(image("auction.png"))
				.header("Authorization", bearer(token)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);
		long postId = objectMapper.readTree(response).get("postId").asLong();
		createdPostIds.add(postId);
		return postId;
	}

	private long auctionId(long postId) {
		return jdbcTemplate.queryForObject(
			"SELECT auction_id FROM auction WHERE post_id = ?",
			Long.class,
			postId
		);
	}

	private int countAuctionBids(long auctionId) {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bid WHERE auction_id = ?", Integer.class, auctionId);
	}

	private int countAuctionPayments(long auctionId) {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM payment WHERE auction_id = ?", Integer.class, auctionId);
	}

	private void chargeWallet(String token, long amount) throws Exception {
		mockMvc.perform(post("/api/wallet/charge")
				.header("Authorization", bearer(token))
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsBytes(Map.of("amount", amount))))
			.andExpect(status().isOk());
	}

	private Map<String, Object> walletOf(long memberId) {
		return jdbcTemplate.queryForMap(
			"SELECT available, held FROM wallet WHERE member_id = ?",
			memberId
		);
	}

	private MockMultipartFile metadata(Map<String, Object> value) throws Exception {
		return new MockMultipartFile(
			"metadata",
			"metadata.json",
			MediaType.APPLICATION_JSON_VALUE,
			objectMapper.writeValueAsBytes(value)
		);
	}

	private MockMultipartFile image(String fileName) {
		return new MockMultipartFile("images", fileName, MediaType.IMAGE_PNG_VALUE, "image".getBytes(StandardCharsets.UTF_8));
	}

	private String accessToken(String prefix) {
		return accessMember(prefix).token();
	}

	private TestMember accessMember(String prefix) {
		Member member = memberService.create(
			uniqueEmail(prefix),
			passwordEncoder.encode("password123"),
			uniqueNickname(prefix)
		);
		String token = jwtProvider.createAccessToken(new UserPrincipal(
			member.getMemberId(),
			member.getEmail(),
			member.getRole().name(),
			member.getStatus().name()
		));
		return new TestMember(member.getMemberId(), token);
	}

	private String bearer(String token) {
		return "Bearer " + token;
	}

	private String uniqueEmail(String prefix) {
		return prefix + "-" + System.nanoTime() + "@example.com";
	}

	private String uniqueNickname(String prefix) {
		return prefix + "-" + System.nanoTime();
	}

	private final class ResultActionsJson {

		private final org.springframework.test.web.servlet.ResultActions resultActions;

		private ResultActionsJson(org.springframework.test.web.servlet.ResultActions resultActions) {
			this.resultActions = resultActions;
		}

		private ResultActionsJson andExpect(org.springframework.test.web.servlet.ResultMatcher matcher) throws Exception {
			resultActions.andExpect(matcher);
			return this;
		}

		private JsonNode andReturnJson() throws Exception {
			String response = resultActions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
			return objectMapper.readTree(response);
		}

		private int andReturnStatus() {
			return resultActions.andReturn().getResponse().getStatus();
		}
	}

	private record PreparedBid(String token, long bidPrice) {
	}

	private record TestMember(Long memberId, String token) {
	}
}
