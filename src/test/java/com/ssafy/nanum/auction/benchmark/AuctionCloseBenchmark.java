package com.ssafy.nanum.auction.benchmark;

import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.auction.application.AuctionCloseRunner;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.NanumApplication;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.StopWatch;

@SpringBootTest(classes = AuctionCloseBenchmark.BenchmarkApplication.class)
@ActiveProfiles("test")
@Tag("benchmark")
@EnabledIf("benchmarkEnabled")
class AuctionCloseBenchmark {

	private static final String BENCHMARK_TITLE_PREFIX = "BENCH_AUCTION_CLOSE_";
	private static final int[] SIZES = {100,1000,2000}; // 마감개수 ,조정가능 , 
	private static final int SWEEP_SIZE = 1000;
	private static final int[] SWEEP_THREADS = {2, 4, 6, 8, 12, 16};
	private static final int MEASURED_RUNS = 3;
	private static final long START_PRICE = 1_000L;
	private static final long BID_PRICE = 1_100L;

	private final AuctionService auctionService;
	private final AuctionCloseRunner auctionCloseRunner;
	private final MemberService memberService;
	private final PasswordEncoder passwordEncoder;
	private final JdbcTemplate jdbcTemplate;
	private final DataSource dataSource;

	static boolean benchmarkEnabled() {
		return Boolean.getBoolean("nanum.benchmark") || "true".equalsIgnoreCase(System.getenv("NANUM_BENCHMARK"));
	}

	@Autowired
	AuctionCloseBenchmark(
		AuctionService auctionService,
		AuctionCloseRunner auctionCloseRunner,
		MemberService memberService,
		PasswordEncoder passwordEncoder,
		JdbcTemplate jdbcTemplate,
		DataSource dataSource
	) {
		this.auctionService = auctionService;
		this.auctionCloseRunner = auctionCloseRunner;
		this.memberService = memberService;
		this.passwordEncoder = passwordEncoder;
		this.jdbcTemplate = jdbcTemplate;
		this.dataSource = dataSource;
	}

	@Test
	void sequentialBaseline() throws IOException {
		Assumptions.assumeTrue("single".equals(benchmarkMode()), "single benchmark mode only");
		int threads = benchmarkThreads();
		BenchmarkMembers members = createBenchmarkMembers(50);
		verifyHeavyPath(members);

		List<BenchmarkResult> results = new ArrayList<>();
		for (int size : SIZES) {
			cleanReseed(size, members);
			measureOnce(size, threads);

			List<Long> measuredTimes = new ArrayList<>();
			for (int run = 0; run < MEASURED_RUNS; run++) {
				cleanReseed(size, members);
				measuredTimes.add(measureOnce(size, threads));
			}
			results.add(BenchmarkResult.of(size, measuredTimes));
		}

		writeResult(results, threads);
	}

	@Test
	void parallelThreadSweep() throws IOException {
		Assumptions.assumeTrue("sweep".equals(benchmarkMode()), "sweep benchmark mode only");
		int size = sweepSize();
		int[] threadCounts = sweepThreads();
		BenchmarkMembers members = createBenchmarkMembers(50);
		verifyHeavyPath(members);

		List<SweepResult> results = new ArrayList<>();
		for (int threads : threadCounts) {
			cleanReseed(size, members);
			measureOnce(size, threads);

			List<Long> measuredTimes = new ArrayList<>();
			List<Integer> peakPendings = new ArrayList<>();
			for (int run = 0; run < MEASURED_RUNS; run++) {
				cleanReseed(size, members);
				MeasuredRun measuredRun = measureOnceWithPending(size, threads);
				measuredTimes.add(measuredRun.elapsedMillis());
				peakPendings.add(measuredRun.peakPending());
			}
			results.add(SweepResult.of(threads, measuredTimes, peakPendings));
		}

		writeSweepResult(results, size);
	}

	private void verifyHeavyPath(BenchmarkMembers members) {
		cleanReseed(2, members);
		measureOnce(2, 1);
		Integer tradeCount = jdbcTemplate.queryForObject(
			"""
			SELECT COUNT(*)
			FROM trade t
			JOIN post p ON p.post_id = t.post_id
			WHERE p.title LIKE ?
			""",
			Integer.class,
			likeBenchmarkTitle()
		);
		if (tradeCount == null || tradeCount != 2) {
			throw new IllegalStateException("Benchmark seed did not enter heavy auction close path. tradeCount=" + tradeCount);
		}
		cleanBenchmarkData();
	}

	private long measureOnce(int expectedSize, int threads) {
		List<Long> auctionIds = auctionService.findOpenEndedBefore(LocalDateTime.now());
		if (auctionIds.size() != expectedSize) {
			throw new IllegalStateException("Expected " + expectedSize + " open ended auctions, but found " + auctionIds.size());
		}

		StopWatch stopWatch = new StopWatch("auction-close-" + modeName(threads) + "-" + expectedSize);
		stopWatch.start();
		auctionCloseRunner.drain(auctionIds, threads);
		stopWatch.stop();
		return stopWatch.getTotalTimeMillis();
	}

	private MeasuredRun measureOnceWithPending(int expectedSize, int threads) {
		List<Long> auctionIds = auctionService.findOpenEndedBefore(LocalDateTime.now());
		if (auctionIds.size() != expectedSize) {
			throw new IllegalStateException("Expected " + expectedSize + " open ended auctions, but found " + auctionIds.size());
		}

		PendingSampler sampler = PendingSampler.start(dataSource);
		StopWatch stopWatch = new StopWatch("auction-close-sweep-threads-" + threads + "-" + expectedSize);
		stopWatch.start();
		try {
			auctionCloseRunner.drain(auctionIds, threads);
		} finally {
			stopWatch.stop();
		}
		return new MeasuredRun(stopWatch.getTotalTimeMillis(), sampler.stopAndGetPeak());
	}

	private void cleanReseed(int size, BenchmarkMembers members) {
		cleanBenchmarkData();
		seedAuctionRows(size, members);
	}

	private BenchmarkMembers createBenchmarkMembers(int poolSize) {
		String suffix = Long.toString(System.nanoTime(), 36).toLowerCase(Locale.ROOT);
		List<Long> sellerIds = new ArrayList<>(poolSize);
		List<Long> buyerIds = new ArrayList<>(poolSize);
		for (int index = 0; index < poolSize; index++) {
			Member seller = memberService.create(
				"auction-close-seller-" + suffix + "-" + index + "@example.com",
				passwordEncoder.encode("password123"),
				"auction-close-seller-" + suffix + "-" + index
			);
			Member buyer = memberService.create(
				"auction-close-buyer-" + suffix + "-" + index + "@example.com",
				passwordEncoder.encode("password123"),
				"auction-close-buyer-" + suffix + "-" + index
			);
			sellerIds.add(seller.getMemberId());
			buyerIds.add(buyer.getMemberId());
		}
		return new BenchmarkMembers(sellerIds, buyerIds);
	}

	private void seedAuctionRows(int size, BenchmarkMembers members) {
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
			new BenchmarkBatchSetter(size, index -> new Object[] {
				postStartId + index,
				members.sellerId(index),
				BENCHMARK_TITLE_PREFIX + token + "_" + index,
				"auction close benchmark content " + index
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
			new BenchmarkBatchSetter(size, index -> new Object[] {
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
			new BenchmarkBatchSetter(size, index -> new Object[] {
				bidStartId + index,
				auctionStartId + index,
				members.buyerId(index),
				BID_PRICE
			})
		);

		jdbcTemplate.batchUpdate(
			"UPDATE auction SET winning_bid_id = ? WHERE auction_id = ?",
			new BenchmarkBatchSetter(size, index -> new Object[] {
				bidStartId + index,
				auctionStartId + index
			})
		);
	}

	private void cleanBenchmarkData() {
		String titlePattern = likeBenchmarkTitle();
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

	private long nextId(String tableName, String idColumn) {
		Long maxId = jdbcTemplate.queryForObject(
			"SELECT COALESCE(MAX(" + idColumn + "), 0) + 1 FROM " + tableName,
			Long.class
		);
		return maxId == null ? 1L : maxId;
	}

	private void writeResult(List<BenchmarkResult> results, int threads) throws IOException {
		Path resultDirectory = Path.of("result");
		Files.createDirectories(resultDirectory);
		int nextNumber = nextResultNumber(resultDirectory);
		Path resultFile = resultDirectory.resolve("test" + nextNumber + ".md");
		Files.writeString(resultFile, renderMarkdown(nextNumber, results, threads), StandardCharsets.UTF_8);
	}

	private void writeSweepResult(List<SweepResult> results, int size) throws IOException {
		Path resultDirectory = Path.of("result");
		Files.createDirectories(resultDirectory);
		int nextNumber = nextResultNumber(resultDirectory);
		Path resultFile = resultDirectory.resolve("test" + nextNumber + ".md");
		Files.writeString(resultFile, renderSweepMarkdown(nextNumber, results, size), StandardCharsets.UTF_8);
	}

	private int nextResultNumber(Path resultDirectory) throws IOException {
		try (var files = Files.list(resultDirectory)) {
			return files
				.map(path -> path.getFileName().toString())
				.filter(name -> name.matches("test\\d+\\.md"))
				.map(name -> name.substring(4, name.length() - 3))
				.mapToInt(Integer::parseInt)
				.max()
				.orElse(0) + 1;
		}
	}

	private String renderMarkdown(int resultNumber, List<BenchmarkResult> results, int threads) {
		StringBuilder markdown = new StringBuilder();
		markdown.append("# 경매 마감 벤치마크 - test").append(resultNumber).append("\n\n");
		markdown.append("## 측정 환경\n");
		markdown.append("- 모드: ").append(modeName(threads)).append("\n");
		markdown.append("- 스레드 수: ").append(Math.max(1, threads)).append("\n");
		markdown.append("- 앱 논리 코어: ").append(Runtime.getRuntime().availableProcessors()).append("\n");
		markdown.append("- DB: Testcontainers MySQL 8.4\n");
		markdown.append("- HikariCP maximum-pool-size: ").append(hikariPoolSize()).append("\n");
		markdown.append("- 측정 시각: ").append(LocalDateTime.now()).append("\n\n");
		markdown.append("## 결과 (단위: ms, 워밍업 제외 3회 -> 중앙값)\n");
		markdown.append("| N | run1 | run2 | run3 | median |\n");
		markdown.append("|---:|---:|---:|---:|---:|\n");
		for (BenchmarkResult result : results) {
			markdown.append("| ")
				.append(result.size())
				.append(" | ")
				.append(result.times().get(0))
				.append(" | ")
				.append(result.times().get(1))
				.append(" | ")
				.append(result.times().get(2))
				.append(" | ")
				.append(result.median())
				.append(" |\n");
		}
		markdown.append("\n## 메모\n");
		markdown.append("- 스케줄러 메서드는 직접 호출하지 않고, findOpenEndedBefore 결과를 타이머 밖에서 잡은 뒤 AuctionCloseRunner.drain(ids, threads)만 측정했다.\n");
		markdown.append("- 각 측정 전 새 OPEN 경매를 재시드해 멱등 처리로 인한 0건 측정을 피했다.\n");
		markdown.append("- seller/buyer 풀을 round-robin으로 배정해 단일 회원 row에만 FK 참조가 몰리지 않게 했다.\n");
		return markdown.toString();
	}

	private String renderSweepMarkdown(int resultNumber, List<SweepResult> results, int size) {
		StringBuilder markdown = new StringBuilder();
		markdown.append("# 경매 마감 벤치마크 - test").append(resultNumber).append(" (스레드 스윕)\n\n");
		markdown.append("## 측정 환경\n");
		markdown.append("- 모드: 병렬 스윕 (parallel sweep)\n");
		markdown.append("- N: ").append(size).append(" (고정)\n");
		markdown.append("- 스레드 후보: ").append(Arrays.toString(results.stream().mapToInt(SweepResult::threads).toArray())).append("\n");
		markdown.append("- 앱 논리 코어: ").append(Runtime.getRuntime().availableProcessors()).append("\n");
		markdown.append("- DB: Testcontainers MySQL 8.4\n");
		markdown.append("- HikariCP maximum-pool-size: ").append(hikariPoolSize()).append("\n");
		markdown.append("- 측정 시각: ").append(LocalDateTime.now()).append("\n\n");
		markdown.append("## 결과 (단위: ms, 워밍업 제외 3회 -> 중앙값)\n");
		markdown.append("| threads | run1 | run2 | run3 | median(ms) | peak pending |\n");
		markdown.append("|---:|---:|---:|---:|---:|---:|\n");
		for (SweepResult result : results) {
			markdown.append("| ")
				.append(result.threads())
				.append(" | ")
				.append(result.times().get(0))
				.append(" | ")
				.append(result.times().get(1))
				.append(" | ")
				.append(result.times().get(2))
				.append(" | ")
				.append(result.median())
				.append(" | ")
				.append(result.peakPending())
				.append(" |\n");
		}
		markdown.append("\n## 참고\n");
		markdown.append("- threads=1은 같은 하네스에서 측정한 순차 기준선이다.\n");
		markdown.append("- peak pending은 HikariCP `threadsAwaitingConnection`을 drain 실행 중 샘플링한 최댓값이다.\n");
		markdown.append("- 무릎/운영 상한 판단은 이 표를 보고 별도 분석한다.\n");
		return markdown.toString();
	}

	private String benchmarkMode() {
		String fromSystemProperty = System.getProperty("nanum.benchmark.mode");
		String fromEnvironment = System.getenv("NANUM_BENCHMARK_MODE");
		String value = fromSystemProperty == null || fromSystemProperty.isBlank() ? fromEnvironment : fromSystemProperty;
		if (value == null || value.isBlank()) {
			return "single";
		}
		return value.trim().toLowerCase(Locale.ROOT);
	}

	private int benchmarkThreads() {
		String fromSystemProperty = System.getProperty("nanum.benchmark.threads");
		String fromEnvironment = System.getenv("NANUM_BENCHMARK_THREADS");
		String value = fromSystemProperty == null || fromSystemProperty.isBlank() ? fromEnvironment : fromSystemProperty;
		if (value == null || value.isBlank()) {
			return 1;
		}
		return Math.max(1, Integer.parseInt(value));
	}

	private int sweepSize() {
		String fromSystemProperty = System.getProperty("nanum.benchmark.sweep-size");
		String fromEnvironment = System.getenv("NANUM_BENCHMARK_SWEEP_SIZE");
		String value = fromSystemProperty == null || fromSystemProperty.isBlank() ? fromEnvironment : fromSystemProperty;
		if (value == null || value.isBlank()) {
			return SWEEP_SIZE;
		}
		return Math.max(1, Integer.parseInt(value));
	}

	private int[] sweepThreads() {
		String fromSystemProperty = System.getProperty("nanum.benchmark.sweep-threads");
		String fromEnvironment = System.getenv("NANUM_BENCHMARK_SWEEP_THREADS");
		String value = fromSystemProperty == null || fromSystemProperty.isBlank() ? fromEnvironment : fromSystemProperty;
		if (value == null || value.isBlank()) {
			return SWEEP_THREADS;
		}
		return Arrays.stream(value.split(","))
			.map(String::trim)
			.filter(part -> !part.isBlank())
			.mapToInt(Integer::parseInt)
			.map(thread -> Math.max(1, thread))
			.toArray();
	}

	private String modeName(int threads) {
		int safeThreads = Math.max(1, threads);
		if (safeThreads == 1) {
			return "순차 (sequential baseline)";
		}
		return "병렬 (parallel, threads=" + safeThreads + ")";
	}

	private String hikariPoolSize() {
		if (dataSource instanceof HikariDataSource hikariDataSource) {
			return Integer.toString(hikariDataSource.getMaximumPoolSize());
		}
		return "unknown (" + dataSource.getClass().getSimpleName() + ")";
	}

	private String likeBenchmarkTitle() {
		return BENCHMARK_TITLE_PREFIX + "%";
	}

	@SpringBootConfiguration
	@EnableAutoConfiguration
	@ConfigurationPropertiesScan(basePackages = "com.ssafy.nanum")
	@ComponentScan(
		basePackages = "com.ssafy.nanum",
		excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = NanumApplication.class)
	)
	@MapperScan({
		"com.ssafy.nanum.member.repository",
		"com.ssafy.nanum.post.repository",
		"com.ssafy.nanum.auction.infrastructure",
		"com.ssafy.nanum.payment.infrastructure",
		"com.ssafy.nanum.donation.infrastructure",
		"com.ssafy.nanum.trade.infrastructure",
		"com.ssafy.nanum.temperature.repository",
		"com.ssafy.nanum.chat.repository",
		"com.ssafy.nanum.notification.repository",
		"com.ssafy.nanum.wallet.repository"
	})
	static class BenchmarkApplication {
	}

	private record BenchmarkMembers(List<Long> sellerIds, List<Long> buyerIds) {

		private Long sellerId(int index) {
			return sellerIds.get(index % sellerIds.size());
		}

		private Long buyerId(int index) {
			return buyerIds.get(index % buyerIds.size());
		}
	}

	private record BenchmarkResult(int size, List<Long> times, long median) {

		private static BenchmarkResult of(int size, List<Long> times) {
			List<Long> sorted = times.stream()
				.sorted(Comparator.naturalOrder())
				.toList();
			return new BenchmarkResult(size, List.copyOf(times), sorted.get(sorted.size() / 2));
		}
	}

	private record SweepResult(int threads, List<Long> times, long median, int peakPending) {

		private static SweepResult of(int threads, List<Long> times, List<Integer> peakPendings) {
			List<Long> sorted = times.stream()
				.sorted(Comparator.naturalOrder())
				.toList();
			int peakPending = peakPendings.stream()
				.mapToInt(Integer::intValue)
				.max()
				.orElse(0);
			return new SweepResult(threads, List.copyOf(times), sorted.get(sorted.size() / 2), peakPending);
		}
	}

	private record MeasuredRun(long elapsedMillis, int peakPending) {
	}

	private static final class PendingSampler {

		private final ScheduledExecutorService executor;
		private final AtomicInteger peak;

		private PendingSampler(ScheduledExecutorService executor, AtomicInteger peak) {
			this.executor = executor;
			this.peak = peak;
		}

		private static PendingSampler start(DataSource dataSource) {
			AtomicInteger peak = new AtomicInteger();
			if (!(dataSource instanceof HikariDataSource hikariDataSource)) {
				return new PendingSampler(null, peak);
			}
			HikariPoolMXBean poolMXBean = hikariDataSource.getHikariPoolMXBean();
			if (poolMXBean == null) {
				return new PendingSampler(null, peak);
			}
			ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
				Thread thread = new Thread(runnable, "auction-close-pending-sampler");
				thread.setDaemon(true);
				return thread;
			});
			executor.scheduleAtFixedRate(
				() -> peak.accumulateAndGet(poolMXBean.getThreadsAwaitingConnection(), Math::max),
				0,
				50,
				TimeUnit.MILLISECONDS
			);
			return new PendingSampler(executor, peak);
		}

		private int stopAndGetPeak() {
			if (executor != null) {
				executor.shutdownNow();
			}
			return peak.get();
		}
	}

	private record BenchmarkBatchSetter(int batchSize, IndexedValues indexedValues)
		implements org.springframework.jdbc.core.BatchPreparedStatementSetter {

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
