package com.ssafy.nanum.auction.benchmark;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.aop.Advisor;
import org.springframework.aop.aspectj.AbstractAspectJAdvice;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Interactive, isolated capture server. No production endpoints or delays are added. */
@SpringBootTest(classes = AuctionBidPoolDiagnosticTest.DiagnosticApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=", "spring.application.name=morak", "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.datasource.hikari.maximum-pool-size=10", "spring.datasource.hikari.minimum-idle=10",
        "spring.datasource.hikari.pool-name=morak-pool", "server.tomcat.threads.max=300",
        "logging.level.root=WARN", "logging.level.com.zaxxer.hikari.pool.HikariPool=DEBUG",
        "app.pg.provider=mock", "app.ai.provider=mock", "jwt.access-validity=PT12H"
    })
@ActiveProfiles({"test", "bid-pool-diagnostic"})
@EnabledIfEnvironmentVariable(named = "NANUM_PORTFOLIO_CAPTURE", matches = "true")
@Tag("benchmark")
@Testcontainers
class AuctionPortfolioCaptureTest {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("morak").withUsername("morak").withPassword("diagnostic")
        .withEnv("MYSQL_ROOT_HOST", "%").withCommand("--performance-schema=ON", "--max-connections=100");
    @Container static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4.11").withExposedPorts(6379);

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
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
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @LocalServerPort int port;
    private Path output;
    private final AtomicReference<String> phase = new AtomicReference<>("preparing");
    private Map<String, Object> initialChecksums;
    private HikariDataSource pool;

    @Test void serveUntilCaptureIsFinished() throws Exception {
        output = Path.of(System.getenv("PORTFOLIO_OUTPUT")).toAbsolutePath();
        Files.createDirectories(output);
        pool = dataSource.unwrap(HikariDataSource.class);
        List<String> tokens = new ArrayList<>();
        String encoded = passwords.encode("portfolio-local-password");
        long seller = members.create("seller@portfolio.example", encoded, "촬영용판매자").getMemberId();
        for (int i = 0; i < 200; i++) {
            Member member = members.create("bidder-" + i + "@portfolio.example", encoded, "촬영입찰자" + i);
            wallets.deposit(member.getMemberId(), 1_000_000_000_000L, "DIAGNOSTIC", (long) i);
            tokens.add(jwt.createAccessToken(new UserPrincipal(member.getMemberId(), member.getEmail(),
                member.getRole().name(), member.getStatus().name())));
        }
        long targetPost = createPost(seller, "입찰 경합 재현용 경매", Post.TradeType.AUCTION);
        long auction = jdbc.queryForObject("SELECT auction_id FROM auction WHERE post_id=?", Long.class, targetPost);
        for (int i = 1; i <= 10; i++) {
            createPost(seller, "촬영용 경매 물품 " + i, Post.TradeType.AUCTION);
            createPost(seller, "촬영용 나눔 물품 " + i, Post.TradeType.DONATION);
        }
        write("fixture.json", Map.of("baseUrl", "http://127.0.0.1:" + port, "auctionId", auction,
            "postId", targetPost, "tokens", tokens, "startPrice", 1000, "bidStep", 100,
            "listPath", "/api/posts?page=0&size=10&sort=LATEST"));
        var dump = MYSQL.execInContainer("mysqldump", "-uroot", "-p" + MYSQL.getPassword(),
            "--single-transaction", "--no-tablespaces", "--set-gtid-purged=OFF",
            "--result-file=/tmp/portfolio-initial.sql", MYSQL.getDatabaseName());
        assertThat(dump.getExitCode()).as("snapshot: %s", dump.getStderr()).isZero();
        initialChecksums = checksums();
        write("initial-checksums.json", initialChecksums);
        write("environment.json", Map.ofEntries(
            Map.entry("serverPid", ProcessHandle.current().pid()), Map.entry("serverPort", port),
            Map.entry("baseUrl", "http://127.0.0.1:" + port), Map.entry("poolMax", 10),
            Map.entry("bidVus", 200), Map.entry("readerVus", 2), Map.entry("durationSeconds", 60),
            Map.entry("readerThinkTimeMs", 100), Map.entry("mysqlContainerId", MYSQL.getContainerId()),
            Map.entry("redisContainerId", REDIS.getContainerId()), Map.entry("java", System.getProperty("java.version")),
            Map.entry("mysqlImage", MYSQL.getDockerImageName()), Map.entry("redisImage", REDIS.getDockerImageName()),
            Map.entry("scope", "Local reproduction; external k6; isolated Testcontainers; no artificial transaction delay"),
            Map.entry("reset", "Restore identical full SQL snapshot before every warmup/smoke/measurement"),
            Map.entry("scheduledJobsEnabled", false)));
        write("dbeaver-connection.json", Map.of("host", MYSQL.getHost(), "port", MYSQL.getMappedPort(3306),
            "database", MYSQL.getDatabaseName(), "username", "root", "password", MYSQL.getPassword(),
            "jdbcUrl", MYSQL.getJdbcUrl()));
        Advised proxy = (Advised) auctions;
        Advisor gate = Arrays.stream(proxy.getAdvisors()).filter(a -> a.getAdvice() instanceof AbstractAspectJAdvice advice
            && advice.getAspectName().equals("distributedLockAspect")).findFirst().orElseThrow();
        int index = Arrays.asList(proxy.getAdvisors()).indexOf(gate);
        String lastCommand = "";
        String activeRun = null;
        try (var sampler = new WebResourceSampler(output.resolve("jvm.csv"), pool, phase::get)) {
            publish("idle", "", "");
            Instant expires = Instant.now().plusSeconds(6 * 3600);
            try {
                while (Instant.now().isBefore(expires)) {
                    if (!Files.exists(output.resolve("command.json"))) { TimeUnit.MILLISECONDS.sleep(200); continue; }
                    var command = json.readTree(Files.readString(output.resolve("command.json")));
                    String id = command.path("id").asText();
                    if (id.equals(lastCommand)) { TimeUnit.MILLISECONDS.sleep(200); continue; }
                    lastCommand = id;
                    String action = command.path("action").asText();
                    String mode = command.path("mode").asText();
                    if (action.equals("finish")) { publish("finished", id, ""); return; }
                    try {
                        if (action.equals("prepare")) {
                            if (activeRun != null) throw new IllegalStateException("Complete the current run first");
                            if (!id.matches("[a-zA-Z0-9-]+") || !List.of("baseline", "redis").contains(mode))
                                throw new IllegalArgumentException("Invalid run id/mode");
                            publish("resetting", id, "");
                            waitForIdle();
                            var reset = MYSQL.execInContainer("mysql", "-uroot", "-p" + MYSQL.getPassword(),
                                MYSQL.getDatabaseName(), "-e", "source /tmp/portfolio-initial.sql");
                            assertThat(reset.getExitCode()).as("restore: %s", reset.getStderr()).isZero();
                            assertThat(REDIS.execInContainer("redis-cli", "FLUSHDB").getExitCode()).isZero();
                            boolean installed = Arrays.asList(proxy.getAdvisors()).contains(gate);
                            if (mode.equals("baseline") && installed) proxy.removeAdvisor(gate);
                            if (mode.equals("redis") && !installed) proxy.addAdvisor(index, gate);
                            Map<String, Object> restored = checksums();
                            assertThat(restored).as("identical initial database rows").isEqualTo(initialChecksums);
                            Files.createDirectories(output.resolve(id));
                            write(id + "/initial-state.json", Map.of("mode", mode, "at", Instant.now().toString(),
                                "checksumsMatch", true, "checksums", restored, "poolMax", pool.getMaximumPoolSize(),
                                "winningBidCount", jdbc.queryForObject("SELECT COUNT(*) FROM bid", Long.class),
                                "bidderWalletTotal", jdbc.queryForObject("SELECT SUM(available+held) FROM wallet w JOIN member m USING(member_id) WHERE m.email LIKE 'bidder-%@portfolio.example'", Long.class)));
                            activeRun = id;
                            publish("ready", id, mode);
                        } else if (action.equals("complete")) {
                            if (activeRun == null) throw new IllegalStateException("No prepared run");
                            waitForIdle();
                            verifyIntegrity(activeRun);
                            activeRun = null;
                            publish("complete", id, mode);
                        } else throw new IllegalArgumentException("Unknown action");
                    } catch (Exception | AssertionError error) {
                        write("failure.json", Map.of("id", id, "error", error.toString(), "at", Instant.now().toString()));
                        publish("error", id, mode);
                        throw error;
                    }
                }
                throw new IllegalStateException("Capture server expired after six hours");
            } finally {
                if (!Arrays.asList(proxy.getAdvisors()).contains(gate)) proxy.addAdvisor(index, gate);
            }
        }
    }

    private long createPost(long seller, String title, Post.TradeType type) {
        return posts.create(seller, new PostCreateRequest(title, "포트폴리오 로컬 재현용 데이터", type, "기타", "서울",
            type == Post.TradeType.AUCTION ? 1000L : null, null,
            type == Post.TradeType.AUCTION ? LocalDateTime.now().plusDays(1) : null),
            List.of(new StoredFile("fixture.svg", "fixture.svg", "fixture.svg", "/diagnostic-fixture.svg", "image/svg+xml", 1))).getPostId();
    }

    private Map<String, Object> checksums() throws Exception {
        Map<String, Object> result = new LinkedHashMap<>();
        try (Connection connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
             Statement statement = connection.createStatement()) {
            List<String> tables = new ArrayList<>();
            try (ResultSet rows = statement.executeQuery("SHOW TABLES")) { while (rows.next()) tables.add(rows.getString(1)); }
            for (String table : tables) {
                try (ResultSet rows = statement.executeQuery("CHECKSUM TABLE `" + table + "` EXTENDED")) {
                    rows.next(); result.put(table, rows.getString("Checksum"));
                }
            }
        }
        return result;
    }

    private void waitForIdle() throws Exception {
        int consecutive = 0;
        for (int i = 0; i < 300; i++) {
            var bean = pool.getHikariPoolMXBean();
            if (bean.getActiveConnections() == 0 && bean.getThreadsAwaitingConnection() == 0) consecutive++;
            else consecutive = 0;
            if (consecutive >= 5) return;
            TimeUnit.MILLISECONDS.sleep(100);
        }
        throw new IllegalStateException("Requests did not drain; refusing to reset a busy database");
    }

    private void verifyIntegrity(String run) throws Exception {
        Map<String, Long> violations = new LinkedHashMap<>();
        violations.put("wrongWinningCount", jdbc.queryForObject("SELECT COUNT(*) FROM auction a WHERE a.winning_bid_id IS NOT NULL AND (SELECT COUNT(*) FROM bid b WHERE b.auction_id=a.auction_id AND b.status='WINNING')<>1", Long.class));
        violations.put("wrongWinningPrice", jdbc.queryForObject("SELECT COUNT(*) FROM auction a JOIN bid b ON b.bid_id=a.winning_bid_id WHERE a.current_price<>b.bid_price OR b.status<>'WINNING' OR b.auction_id<>a.auction_id", Long.class));
        violations.put("wrongHighestBid", jdbc.queryForObject("SELECT COUNT(*) FROM auction a WHERE a.winning_bid_id IS NOT NULL AND a.current_price<>(SELECT MAX(b.bid_price) FROM bid b WHERE b.auction_id=a.auction_id)", Long.class));
        violations.put("wrongHeldBalance", jdbc.queryForObject("SELECT COUNT(*) FROM wallet w WHERE w.held<>(SELECT COALESCE(SUM(b.bid_price),0) FROM bid b WHERE b.member_id=w.member_id AND b.status='WINNING')", Long.class));
        violations.put("wrongWalletTotal", jdbc.queryForObject("SELECT COUNT(*) FROM wallet w JOIN member m USING(member_id) WHERE m.email LIKE 'bidder-%@portfolio.example' AND w.available+w.held<>1000000000000", Long.class));
        violations.put("negativeWalletBalance", jdbc.queryForObject("SELECT COUNT(*) FROM wallet WHERE available<0 OR held<0", Long.class));
        write(run + "/integrity.json", Map.of("at", Instant.now().toString(), "violations", violations,
            "successfulBidRows", jdbc.queryForObject("SELECT COUNT(*) FROM bid", Long.class)));
        assertThat(violations.values()).allSatisfy(value -> assertThat(value).isZero());
    }

    private void publish(String value, String id, String mode) throws Exception {
        phase.set(value + (id.isEmpty() ? "" : ":" + id));
        write("control.json", Map.of("phase", value, "id", id, "mode", mode, "at", Instant.now().toString()));
        System.out.println("PORTFOLIO " + value + " " + id + " " + output);
    }
    private void write(String file, Object value) throws Exception {
        Path target = output.resolve(file);
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(temporary, json.writerWithDefaultPrettyPrinter().writeValueAsString(value));
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
    }
}
