package com.ssafy.nanum.auction.benchmark;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.NanumApplication;
import com.ssafy.nanum.auction.application.AuctionService;
import com.ssafy.nanum.global.security.UserPrincipal;
import com.ssafy.nanum.global.security.jwt.JwtProvider;
import com.ssafy.nanum.global.storage.StoredFile;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.post.domain.Post;
import com.ssafy.nanum.post.dto.PostCreateRequest;
import com.ssafy.nanum.post.service.PostService;
import com.ssafy.nanum.wallet.service.WalletService;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.aop.Advisor;
import org.springframework.aop.aspectj.AbstractAspectJAdvice;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Opt-in, real HTTP/MySQL/Redis incident reproduction. No sleeps or artificial locks
 * are inserted into application transactions. Only the Redis advisor is removed
 * temporarily for the baseline; the same controller and DB transaction are used.
 */
@SpringBootTest(classes = AuctionBidPoolDiagnosticTest.DiagnosticApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.config.import=",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.datasource.hikari.maximum-pool-size=10",
        "spring.datasource.hikari.minimum-idle=10",
        "spring.datasource.hikari.pool-name=bid-diagnostic",
        "spring.datasource.hikari.connection-timeout=30000",
        "server.tomcat.threads.max=300",
        "app.pg.provider=mock", "app.ai.provider=mock",
        "logging.level.root=WARN"
    })
@ActiveProfiles({"test", "bid-pool-diagnostic"})
@Tag("benchmark")
@EnabledIfEnvironmentVariable(named = "NANUM_BID_DIAGNOSTIC", matches = "true")
@Testcontainers
class AuctionBidPoolDiagnosticTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("bid_diagnostic").withUsername("nanum").withPassword("diagnostic")
        .withEnv("MYSQL_ROOT_HOST", "%")
        .withCommand("--performance-schema=ON", "--max-connections=100");

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4.11")
        .withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired AuctionService auctions;
    @Autowired MemberService members;
    @Autowired WalletService wallets;
    @Autowired PostService posts;
    @Autowired JwtProvider jwt;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired ObjectMapper json;
    @LocalServerPort int port;

    private final HttpClient client = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10)).build();
    private final List<String> tokens = new ArrayList<>();
    private long sellerId;
    private Path output;

    @Test
    void tracePoolWaitsToMysqlAndCompareRedisGate() throws Exception {
        int vus = envInt("BID_DIAGNOSTIC_VUS", 200);
        int seconds = envInt("BID_DIAGNOSTIC_SECONDS", 30);
        int repeats = envInt("BID_DIAGNOSTIC_REPEATS", 3);
        int readerVus = envInt("BID_DIAGNOSTIC_READER_VUS", 2);
        assertThat(readerVus).as("list reader VUs").isGreaterThanOrEqualTo(0);
        output = Path.of("result", "bid-pool-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneId.of("Asia/Seoul")).format(Instant.now()));
        Files.createDirectories(output);
        System.out.println("BID_DIAGNOSTIC output=" + output.toAbsolutePath());
        String encoded = passwords.encode("diagnostic-password");
        sellerId = members.create("seller@diagnostic.example", encoded, "diagnostic-seller").getMemberId();
        for (int i = 0; i < vus; i++) {
            Member member = members.create("bidder-" + i + "@diagnostic.example", encoded, "diagnostic-" + i);
            wallets.deposit(member.getMemberId(), 1_000_000_000_000L, "DIAGNOSTIC", (long) i);
            tokens.add(jwt.createAccessToken(new UserPrincipal(member.getMemberId(), member.getEmail(),
                member.getRole().name(), member.getStatus().name())));
        }
        HikariDataSource pool = dataSource.unwrap(HikariDataSource.class);
        try (Connection observer = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword())) {
            writeJson(output.resolve("environment.json"), Map.ofEntries(
                Map.entry("startedAt", Instant.now().toString()), Map.entry("timezone", "Asia/Seoul"),
                Map.entry("java", System.getProperty("java.version")),
                Map.entry("os", System.getProperty("os.name")),
                Map.entry("logicalProcessors", Runtime.getRuntime().availableProcessors()),
                Map.entry("mysql", rows(observer, "SELECT VERSION() AS version, @@performance_schema AS performance_schema")),
                Map.entry("mysqlImage", MYSQL.getDockerImageName()), Map.entry("redisImage", REDIS.getDockerImageName()),
                Map.entry("poolMax", pool.getMaximumPoolSize()), Map.entry("vus", vus),
                Map.entry("seconds", seconds), Map.entry("repeats", repeats),
                Map.entry("readerVus", readerVus), Map.entry("readerThinkTimeMs", 100),
                Map.entry("hikariSampleMs", 25), Map.entry("databaseSampleMs", 500),
                Map.entry("artificialTransactionDelay", false), Map.entry("scheduledJobsEnabled", false),
                Map.entry("databaseObserver", "dedicated root connection outside application pool"),
                Map.entry("comparison", "same HTTP endpoint; baseline removes only Redis AOP advisor; DB FOR UPDATE retained")));
        }
        Advised proxy = (Advised) auctions;
        Advisor redisAdvisor = Arrays.stream(proxy.getAdvisors())
            .filter(a -> a.getAdvice() instanceof AbstractAspectJAdvice advice
                && advice.getAspectName().equals("distributedLockAspect"))
            .findFirst().orElseThrow(() -> new IllegalStateException("Redis advisor not found"));
        int advisorIndex = Arrays.asList(proxy.getAdvisors()).indexOf(redisAdvisor);
        List<Map<String, Object>> results = new ArrayList<>();
        try {
            proxy.removeAdvisor(redisAdvisor);
            run("warmup-mysql", Math.min(30, vus), 4, pool);
            proxy.addAdvisor(advisorIndex, redisAdvisor);
            run("warmup-redis", Math.min(30, vus), 4, pool);
            for (int repeat = 1; repeat <= repeats; repeat++) {
                // Alternate order to reduce warm-up/order bias.
                for (boolean gate : repeat % 2 == 1 ? List.of(false, true) : List.of(true, false)) {
                    boolean installed = Arrays.asList(proxy.getAdvisors()).contains(redisAdvisor);
                    if (gate && !installed) proxy.addAdvisor(advisorIndex, redisAdvisor);
                    if (!gate && installed) proxy.removeAdvisor(redisAdvisor);
                    results.add(run("run" + repeat + (gate ? "-redis" : "-mysql"), vus, seconds, pool));
                    writeJson(output.resolve("summary.json"), results);
                }
            }
        } finally {
            if (!Arrays.asList(proxy.getAdvisors()).contains(redisAdvisor)) proxy.addAdvisor(advisorIndex, redisAdvisor);
            writeJson(output.resolve("summary.json"), results);
        }
        assertThat(results).hasSize(repeats * 2);
        assertThat(results.stream().anyMatch(r -> r.get("name").toString().endsWith("-mysql")
            && ((Number) r.get("saturatedSamples")).longValue() > 0
            && ((Number) r.get("maxAuctionLockWaiters")).longValue() > 0))
            .as("Natural load must actually reproduce both pool saturation and auction row waits").isTrue();
        assertThat(results).allSatisfy(r -> {
            assertThat(((Number) r.get("serverErrors")).longValue()).as(r.get("name") + " server errors").isZero();
            assertThat(((Number) r.get("transportErrors")).longValue()).as(r.get("name") + " transport errors").isZero();
        });
        verifyIntegrity();
    }

    private Map<String, Object> run(String name, int vus, int seconds, HikariDataSource pool) throws Exception {
        int readerVus = envInt("BID_DIAGNOSTIC_READER_VUS", 2);
        Path directory = Files.createDirectories(output.resolve(name));
        Post post = posts.create(sellerId, new PostCreateRequest("DIAG_" + name, "Pool incident reproduction",
            Post.TradeType.AUCTION, "기타", "서울", 1_000L, null, LocalDateTime.now().plusDays(1)),
            List.of(new StoredFile("fixture.png", "fixture.png", "fixture.png", "/fixture.png", "image/png", 1)));
        long auctionId = jdbc.queryForObject("SELECT auction_id FROM auction WHERE post_id = ?", Long.class, post.getPostId());
        AtomicLong price = new AtomicLong(1_000L);
        Queue<RequestSample> requests = new ConcurrentLinkedQueue<>();
        Queue<PoolSample> samples = new ConcurrentLinkedQueue<>();
        Queue<Map<String, Object>> snapshots = new ConcurrentLinkedQueue<>();
        Queue<String> observerErrors = new ConcurrentLinkedQueue<>();
        AtomicReference<PoolSample> latest = new AtomicReference<>();
        AtomicReference<PoolSample> firstSaturation = new AtomicReference<>();
        AtomicLong maxWaiters = new AtomicLong();
        CountDownLatch start = new CountDownLatch(1);
        AtomicLong deadline = new AtomicLong();
        long origin = System.nanoTime();
        var workers = Executors.newFixedThreadPool(vus + readerVus);
        var monitoring = Executors.newScheduledThreadPool(2);
        List<Future<?>> tasks = new ArrayList<>();
        try (Connection observer = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword())) {
            HikariPoolMXBean bean = pool.getHikariPoolMXBean();
            monitoring.scheduleAtFixedRate(() -> {
                PoolSample sample = new PoolSample(Instant.now().toString(), (System.nanoTime() - origin) / 1_000_000,
                    bean.getActiveConnections(), bean.getIdleConnections(), bean.getTotalConnections(),
                    pool.getMaximumPoolSize(), bean.getThreadsAwaitingConnection());
                samples.add(sample);
                latest.set(sample);
                if (sample.saturated()) firstSaturation.compareAndSet(null, sample);
            }, 0, 25, TimeUnit.MILLISECONDS);
            monitoring.scheduleAtFixedRate(() -> {
                try {
                    PoolSample trigger = latest.get();
                    if (trigger == null) return;
                    // For diagnosis, start DB inspection only AFTER Hikari reports
                    // pool saturation. Redis runs then inspect the known cause.
                    if (name.endsWith("-mysql") && firstSaturation.get() == null) return;
                    Map<String, Object> snapshot = new LinkedHashMap<>();
                    snapshot.put("at", Instant.now().toString());
                    snapshot.put("trigger", trigger);
                    List<Map<String, Object>> locks = rows(observer, """
                        SELECT dl.ENGINE_TRANSACTION_ID, dl.THREAD_ID, t.PROCESSLIST_ID,
                               dl.OBJECT_NAME, dl.INDEX_NAME, dl.LOCK_TYPE, dl.LOCK_MODE,
                               dl.LOCK_STATUS, dl.LOCK_DATA
                        FROM performance_schema.data_locks dl
                        LEFT JOIN performance_schema.threads t ON t.THREAD_ID = dl.THREAD_ID
                        WHERE dl.OBJECT_SCHEMA = 'bid_diagnostic'
                          AND dl.OBJECT_NAME = 'auction' AND dl.LOCK_STATUS = 'WAITING'
                        """);
                    snapshot.put("auctionWaitingLocks", locks);
                    long targetWaiters = locks.stream().filter(l -> String.valueOf(auctionId).equals(l.get("LOCK_DATA"))).count();
                    maxWaiters.accumulateAndGet(targetWaiters, Math::max);
                    snapshot.put("waitEdges", rows(observer, """
                        SELECT w.REQUESTING_ENGINE_TRANSACTION_ID, w.BLOCKING_ENGINE_TRANSACTION_ID,
                               w.REQUESTING_THREAD_ID, w.BLOCKING_THREAD_ID,
                               r.OBJECT_NAME, r.LOCK_DATA, r.LOCK_MODE, r.LOCK_STATUS
                        FROM performance_schema.data_lock_waits w
                        JOIN performance_schema.data_locks r
                          ON r.ENGINE_LOCK_ID = w.REQUESTING_ENGINE_LOCK_ID AND r.ENGINE = w.ENGINE
                        WHERE r.OBJECT_SCHEMA = 'bid_diagnostic' AND r.OBJECT_NAME = 'auction'
                        """));
                    snapshot.put("processlist", rows(observer, "SHOW FULL PROCESSLIST"));
                    snapshots.add(snapshot);
                } catch (Exception e) {
                    observerErrors.add(e.toString());
                }
            }, 100, 500, TimeUnit.MILLISECONDS);
            for (int i = 0; i < vus; i++) {
                final String token = tokens.get(i);
                tasks.add(workers.submit(() -> {
                    start.await();
                    while (System.nanoTime() < deadline.get()) {
                        long nextPrice = price.addAndGet(100);
                        HttpRequest request = HttpRequest.newBuilder(uri("/api/auctions/" + auctionId + "/bids"))
                            .timeout(Duration.ofSeconds(60)).header("Authorization", "Bearer " + token)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"bidPrice\":" + nextPrice + "}")).build();
                        requests.add(send("bid", request));
                    }
                    return null;
                }));
            }
            for (int i = 0; i < readerVus; i++) tasks.add(workers.submit(() -> {
                start.await();
                while (System.nanoTime() < deadline.get()) {
                    requests.add(send("list", HttpRequest.newBuilder(uri("/api/posts?size=10"))
                        .timeout(Duration.ofSeconds(60)).GET().build()));
                    TimeUnit.MILLISECONDS.sleep(100);
                }
                return null;
            }));
            Instant started = Instant.now();
            deadline.set(System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds));
            start.countDown();
            for (Future<?> task : tasks) task.get(seconds + 90L, TimeUnit.SECONDS);
            long completedMs = Duration.between(started, Instant.now()).toMillis();
            monitoring.shutdown();
            assertThat(monitoring.awaitTermination(15, TimeUnit.SECONDS)).isTrue();
            writeJson(directory.resolve("mysql-snapshots.json"), snapshots);
            Files.write(directory.resolve("hikari.csv"), poolCsv(samples), StandardCharsets.UTF_8);
            Files.write(directory.resolve("requests.csv"), requestCsv(requests), StandardCharsets.UTF_8);
            writeJson(directory.resolve("observer-errors.json"), observerErrors);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("name", name); result.put("auctionId", auctionId); result.put("startedAt", started.toString());
            result.put("vus", vus); result.put("offeredLoadSeconds", seconds); result.put("completionMs", completedMs);
            result.put("readerVus", readerVus);
            List<RequestSample> bids = requests.stream().filter(r -> r.kind().equals("bid")).toList();
            List<RequestSample> reads = requests.stream().filter(r -> r.kind().equals("list")).toList();
            result.put("bid", stats(bids)); result.put("list", stats(reads));
            result.put("bidSuccess", stats(bids.stream().filter(r -> r.status() == 200).toList()));
            result.put("bidRejected", stats(bids.stream().filter(r -> r.status() >= 400 && r.status() < 500).toList()));
            result.put("bidsPerSecondIncludingRejections", bids.size() / (completedMs / 1000.0));
            result.put("peakActive", samples.stream().mapToInt(PoolSample::active).max().orElse(0));
            result.put("peakPending", samples.stream().mapToInt(PoolSample::pending).max().orElse(0));
            result.put("poolSamples", samples.size());
            result.put("saturatedSamples", samples.stream().filter(PoolSample::saturated).count());
            result.put("firstPoolSaturation", firstSaturation.get());
            result.put("firstDatabaseInspectionAt", snapshots.isEmpty() ? null : snapshots.peek().get("at"));
            result.put("maxAuctionLockWaiters", maxWaiters.get());
            result.put("mysqlSnapshots", snapshots.size());
            result.put("serverErrors", requests.stream().filter(r -> r.status() >= 500).count());
            result.put("transportErrors", requests.stream().filter(r -> r.status() == 0).count());
            result.put("observerErrors", observerErrors.size());
            writeJson(directory.resolve("summary.json"), result);
            System.out.println("BID_DIAGNOSTIC " + json.writeValueAsString(result));
            assertThat(observerErrors).as(name + " observer errors").isEmpty();
            if (readerVus == 0) assertThat(reads).as("no list requests in bid-only load").isEmpty();
            else assertThat(reads).isNotEmpty().allSatisfy(r -> assertThat(r.status()).isEqualTo(200));
            assertThat(bids).isNotEmpty().allSatisfy(r -> assertThat(r.status()).isIn(200, 400, 403, 409));
            return result;
        } finally {
            start.countDown();
            monitoring.shutdownNow(); workers.shutdownNow();
            workers.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private RequestSample send(String kind, HttpRequest request) {
        String at = Instant.now().toString();
        long begin = System.nanoTime();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            double milliseconds = (System.nanoTime() - begin) / 1_000_000.0;
            String code = response.statusCode() == 200 ? "OK" : json.readTree(response.body()).path("code").asText("UNKNOWN");
            return new RequestSample(at, kind, response.statusCode(), code, milliseconds);
        } catch (Exception e) {
            return new RequestSample(at, kind, 0, e.getClass().getSimpleName(), (System.nanoTime() - begin) / 1_000_000.0);
        }
    }

    private void verifyIntegrity() throws Exception {
        Map<String, Object> integrity = new LinkedHashMap<>();
        integrity.put("invalidWinningCounts", jdbc.queryForObject("""
            SELECT COUNT(*) FROM auction a WHERE a.winning_bid_id IS NOT NULL AND
              (SELECT COUNT(*) FROM bid b WHERE b.auction_id=a.auction_id AND b.status='WINNING') <> 1
            """, Long.class));
        integrity.put("invalidWinningPrices", jdbc.queryForObject("""
            SELECT COUNT(*) FROM auction a JOIN bid b ON a.winning_bid_id=b.bid_id
            WHERE a.current_price<>b.bid_price OR b.status<>'WINNING'
            """, Long.class));
        integrity.put("invalidHeldBalances", jdbc.queryForObject("""
            SELECT COUNT(*) FROM wallet w WHERE w.held <>
              (SELECT COALESCE(SUM(b.bid_price),0) FROM bid b WHERE b.member_id=w.member_id AND b.status='WINNING')
            """, Long.class));
        integrity.put("invalidWalletTotals", jdbc.queryForObject("""
            SELECT COUNT(*) FROM wallet w JOIN member m ON m.member_id=w.member_id
            WHERE m.email LIKE 'bidder-%@diagnostic.example' AND w.available+w.held<>1000000000000
            """, Long.class));
        writeJson(output.resolve("integrity.json"), integrity);
        assertThat(integrity.values()).allSatisfy(value -> assertThat(((Number) value).longValue()).isZero());
    }

    private static List<Map<String, Object>> rows(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(5);
            try (ResultSet result = statement.executeQuery(sql)) {
                List<Map<String, Object>> rows = new ArrayList<>();
                ResultSetMetaData meta = result.getMetaData();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= meta.getColumnCount(); i++) row.put(meta.getColumnLabel(i), result.getString(i));
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    private static Map<String, Object> stats(List<RequestSample> requests) {
        double[] times = requests.stream().mapToDouble(RequestSample::durationMs).sorted().toArray();
        Map<String, Long> statuses = new LinkedHashMap<>();
        for (RequestSample r : requests) statuses.merge(r.status() + ":" + r.code(), 1L, Long::sum);
        return Map.of("count", times.length, "p50Ms", percentile(times, .50), "p95Ms", percentile(times, .95),
            "p99Ms", percentile(times, .99), "maxMs", percentile(times, 1), "statuses", statuses);
    }

    private static double percentile(double[] sorted, double quantile) {
        return sorted.length == 0 ? 0 : sorted[Math.max(0, (int) Math.ceil(sorted.length * quantile) - 1)];
    }

    private static List<String> poolCsv(Queue<PoolSample> samples) {
        List<String> lines = new ArrayList<>(List.of("at,elapsedMs,active,idle,total,max,pending"));
        for (PoolSample s : samples) lines.add(String.format(Locale.ROOT, "%s,%d,%d,%d,%d,%d,%d",
            s.at(), s.elapsedMs(), s.active(), s.idle(), s.total(), s.max(), s.pending()));
        return lines;
    }

    private static List<String> requestCsv(Queue<RequestSample> samples) {
        List<String> lines = new ArrayList<>(List.of("at,kind,status,code,durationMs"));
        for (RequestSample s : samples) lines.add(String.format(Locale.ROOT, "%s,%s,%d,%s,%.6f",
            s.at(), s.kind(), s.status(), s.code(), s.durationMs()));
        return lines;
    }

    private void writeJson(Path path, Object value) throws Exception {
        Files.writeString(path, json.writerWithDefaultPrettyPrinter().writeValueAsString(value), StandardCharsets.UTF_8);
    }

    private URI uri(String path) { return URI.create("http://127.0.0.1:" + port + path); }
    private static int envInt(String name, int fallback) { return Integer.parseInt(System.getenv().getOrDefault(name, "" + fallback)); }
    private record PoolSample(String at, long elapsedMs, int active, int idle, int total, int max, int pending) {
        boolean saturated() { return active == max && idle == 0 && pending > 0; }
    }
    private record RequestSample(String at, String kind, int status, String code, double durationMs) {}

    @Configuration(proxyBeanMethods = false)
    @Profile("bid-pool-diagnostic")
    @EnableAutoConfiguration
    @ConfigurationPropertiesScan(basePackages = "com.ssafy.nanum")
    @ComponentScan(basePackages = "com.ssafy.nanum", excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = NanumApplication.class),
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "com\\.ssafy\\.nanum\\.auction\\.benchmark\\..*")
    })
    @MapperScan({"com.ssafy.nanum.member.repository", "com.ssafy.nanum.post.repository",
        "com.ssafy.nanum.auction.infrastructure", "com.ssafy.nanum.payment.infrastructure",
        "com.ssafy.nanum.donation.infrastructure", "com.ssafy.nanum.trade.infrastructure",
        "com.ssafy.nanum.temperature.repository", "com.ssafy.nanum.chat.repository",
        "com.ssafy.nanum.notification.repository", "com.ssafy.nanum.wallet.repository"})
    static class DiagnosticApplication {}
}
