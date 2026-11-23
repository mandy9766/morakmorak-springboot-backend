package com.ssafy.nanum.auction;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.nanum.auction.application.AuctionCloseRunner;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class AuctionCloseRunnerIntegrationTest {

	private static final String TITLE_PREFIX = "TEST_PARALLEL_AUCTION_CLOSE_";
	private static final long START_PRICE = 1_000L;
	private static final long BID_PRICE = 1_100L;

	private final AuctionCloseRunner auctionCloseRunner;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JdbcTemplate jdbcTemplate;

	@Autowired
	AuctionCloseRunnerIntegrationTest(
		AuctionCloseRunner auctionCloseRunner,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JdbcTemplate jdbcTemplate
	) {
		this.auctionCloseRunner = auctionCloseRunner;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jdbcTemplate = jdbcTemplate;
	}

	@AfterEach
	void cleanUp() {
		cleanBenchmarkData();
	}

	@Test
	void parallelDrainClosesAllAuctionsWithoutDuplicateTrade() {
		int size = 50;
		MemberPool members = createMembers(10);
		cleanBenchmarkData();
		seedAuctionRows(size, members);

		List<Long> auctionIds = listSeededOpenEndedAuctionIds();
		auctionCloseRunner.drain(auctionIds, 8);

		Integer openCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM auction a
			JOIN post p ON p.post_id = a.post_id
			WHERE p.title LIKE ?
			  AND a.status = 'OPEN'
			""",
			Integer.class,
			likeTitle()
		);
		Integer tradeCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM trade t
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			Integer.class,
			likeTitle()
		);
		Integer winningBidCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM bid b
			JOIN auction a ON a.auction_id = b.auction_id
			JOIN post p ON p.post_id = a.post_id
			WHERE p.title LIKE ?
			  AND b.status = 'WINNING'
			""",
			Integer.class,
			likeTitle()
		);
		Integer wonBidCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM bid b
			JOIN auction a ON a.auction_id = b.auction_id
			JOIN post p ON p.post_id = a.post_id
			WHERE p.title LIKE ?
			  AND b.status = 'WON'
			""",
			Integer.class,
			likeTitle()
		);
		Integer chatRoomCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM chat_room cr
			JOIN trade t ON t.trade_id = cr.trade_id
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			Integer.class,
			likeTitle()
		);

		assertThat(auctionIds).hasSize(size);
		assertThat(openCount).isZero();
		assertThat(tradeCount).isEqualTo(size);
		assertThat(winningBidCount).isZero();
		assertThat(wonBidCount).isEqualTo(size);
		assertThat(chatRoomCount).isEqualTo(size);
	}

	private MemberPool createMembers(int poolSize) {
		String suffix = Long.toString(System.nanoTime(), 36).toLowerCase(Locale.ROOT);
		List<Long> sellerIds = new ArrayList<>(poolSize);
		List<Long> buyerIds = new ArrayList<>(poolSize);
		for (int index = 0; index < poolSize; index++) {
			Member seller = memberService.create(
				"parallel-close-seller-" + suffix + "-" + index + "@example.com",
				passwordEncoder.encode("password123"),
				"parallel-close-seller-" + suffix + "-" + index
			);
			Member buyer = memberService.create(
				"parallel-close-buyer-" + suffix + "-" + index + "@example.com",
				passwordEncoder.encode("password123"),
				"parallel-close-buyer-" + suffix + "-" + index
			);
			sellerIds.add(seller.getMemberId());
			buyerIds.add(buyer.getMemberId());
		}
		return new MemberPool(sellerIds, buyerIds);
	}

	private void seedAuctionRows(int size, MemberPool members) {
		long postStartId = nextId("post", "post_id");
		long auctionStartId = nextId("auction", "auction_id");
		long bidStartId = nextId("bid", "bid_id");
		LocalDateTime endAt = LocalDateTime.now().minusMinutes(1);
		String token = Long.toString(System.nanoTime(), 36).toLowerCase(Locale.ROOT);

		jdbcTemplate.batchUpdate(
			"""
			INSERT INTO post (
				post_id,
				member_id,
				title,
				content,
				trade_type,
				status,
				category,
				location,
				view_count,
				favorite_count
			) VALUES (?, ?, ?, ?, 'AUCTION', 'OPEN', '기타', '벤치마크', 0, 0)
			""",
			new IndexedBatchSetter(size, index -> new Object[] {
				postStartId + index,
				members.sellerId(index),
				TITLE_PREFIX + token + "_" + index,
				"parallel auction close test content " + index
			})
		);

		jdbcTemplate.batchUpdate(
			"""
			INSERT INTO auction (
				auction_id,
				post_id,
				start_price,
				current_price,
				buy_now_price,
				bid_unit,
				end_at,
				status,
				winning_bid_id,
				bid_count
			) VALUES (?, ?, ?, ?, NULL, 100, ?, 'OPEN', NULL, 1)
			""",
			new IndexedBatchSetter(size, index -> new Object[] {
				auctionStartId + index,
				postStartId + index,
				START_PRICE,
				BID_PRICE,
				endAt
			})
		);

		jdbcTemplate.batchUpdate(
			"""
			INSERT INTO bid (
				bid_id,
				auction_id,
				member_id,
				bid_price,
				status
			) VALUES (?, ?, ?, ?, 'WINNING')
			""",
			new IndexedBatchSetter(size, index -> new Object[] {
				bidStartId + index,
				auctionStartId + index,
				members.buyerId(index),
				BID_PRICE
			})
		);

		jdbcTemplate.batchUpdate(
			"UPDATE auction SET winning_bid_id = ? WHERE auction_id = ?",
			new IndexedBatchSetter(size, index -> new Object[] {
				bidStartId + index,
				auctionStartId + index
			})
		);
	}

	private void cleanBenchmarkData() {
		String titlePattern = likeTitle();
		jdbcTemplate.update(
			"""
			DELETE n FROM notification n
			LEFT JOIN post p ON p.post_id = n.target_post_id
			LEFT JOIN trade t ON t.trade_id = n.target_trade_id
			LEFT JOIN post tp ON tp.post_id = t.post_id
			WHERE p.title LIKE ? OR tp.title LIKE ?
			""",
			titlePattern,
			titlePattern
		);
		jdbcTemplate.update(
			"""
			DELETE m FROM message m
			JOIN chat_room cr ON cr.chat_room_id = m.chat_room_id
			JOIN trade t ON t.trade_id = cr.trade_id
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update(
			"""
			DELETE crr FROM chat_room_read crr
			JOIN chat_room cr ON cr.chat_room_id = crr.chat_room_id
			JOIN trade t ON t.trade_id = cr.trade_id
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update(
			"""
			DELETE cr FROM chat_room cr
			JOIN trade t ON t.trade_id = cr.trade_id
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update(
			"""
			DELETE t FROM trade t
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update(
			"""
			UPDATE auction a
			JOIN post p ON p.post_id = a.post_id
			SET a.winning_bid_id = NULL
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update(
			"""
			DELETE b FROM bid b
			JOIN auction a ON a.auction_id = b.auction_id
			JOIN post p ON p.post_id = a.post_id
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update(
			"""
			DELETE a FROM auction a
			JOIN post p ON p.post_id = a.post_id
			WHERE p.title LIKE ?
			""",
			titlePattern
		);
		jdbcTemplate.update("DELETE FROM post WHERE title LIKE ?", titlePattern);
	}

	private List<Long> listSeededOpenEndedAuctionIds() {
		return jdbcTemplate.queryForList(
			"""
			SELECT a.auction_id
			FROM auction a
			JOIN post p ON p.post_id = a.post_id
			WHERE p.title LIKE ?
			  AND a.status = 'OPEN'
			  AND a.end_at <= ?
			ORDER BY a.end_at ASC, a.auction_id ASC
			""",
			Long.class,
			likeTitle(),
			LocalDateTime.now()
		);
	}

	private long nextId(String tableName, String idColumn) {
		Long maxId = jdbcTemplate.queryForObject(
			"SELECT COALESCE(MAX(" + idColumn + "), 0) + 1 FROM " + tableName,
			Long.class
		);
		return maxId == null ? 1L : maxId;
	}

	private String likeTitle() {
		return TITLE_PREFIX + "%";
	}

	private record MemberPool(List<Long> sellerIds, List<Long> buyerIds) {

		private Long sellerId(int index) {
			return sellerIds.get(index % sellerIds.size());
		}

		private Long buyerId(int index) {
			return buyerIds.get(index % buyerIds.size());
		}
	}

	private record IndexedBatchSetter(int batchSize, IndexedValues indexedValues) implements BatchPreparedStatementSetter {

		@Override
		public void setValues(java.sql.PreparedStatement ps, int i) throws java.sql.SQLException {
			Object[] values = indexedValues.values(i);
			for (int index = 0; index < values.length; index++) {
				ps.setObject(index + 1, values[index]);
			}
		}

		@Override
		public int getBatchSize() {
			return batchSize;
		}
	}

	@FunctionalInterface
	private interface IndexedValues {

		Object[] values(int index);
	}
}
