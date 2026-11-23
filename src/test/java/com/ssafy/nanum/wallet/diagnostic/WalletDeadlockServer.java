package com.ssafy.nanum.wallet.diagnostic;

import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.wallet.service.WalletService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;

/** 로컬에서만 켜는 수정 전 정산 흐름 재현 서버. 제품 서버와 DB를 사용하지 않는다. */
public class WalletDeadlockServer {
    private static final Logger log = LoggerFactory.getLogger(WalletDeadlockServer.class);
    private final WalletService wallets;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final long lowId;
    private final long highId;
    private final AtomicInteger activeSettlements = new AtomicInteger();
    private volatile CountDownLatch insertsFinished = new CountDownLatch(2);

    WalletDeadlockServer(org.springframework.context.ApplicationContext context) {
        wallets = context.getBean(WalletService.class);
        jdbc = context.getBean(JdbcTemplate.class);
        transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        var members = context.getBean(MemberService.class);
        lowId = members.create("server-a@morak.example", "fixture", "server-A").getMemberId();
        highId = members.create("server-b@morak.example", "fixture", "server-B").getMemberId();
        reset();
    }

    public static void main(String[] args) throws Exception {
        var mysql = new MySQLContainer<>("mysql:8.4.13")
            .withDatabaseName("morak").withUsername("morak").withPassword("diagnostic")
            .withEnv("MYSQL_ROOT_HOST", "%")
            .withCommand("--innodb-print-all-deadlocks=ON");
        mysql.start();
        var application = new SpringApplication(WalletLockUpgradeCaptureTest.WalletTestApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setAdditionalProfiles("test", "wallet-deadlock-capture");
        var context = application.run(
            "--spring.config.import=", "--spring.application.name=morak",
            "--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
            "--spring.datasource.url=" + mysql.getJdbcUrl(),
            "--spring.datasource.username=" + mysql.getUsername(),
            "--spring.datasource.password=" + mysql.getPassword(),
            "--spring.datasource.hikari.maximum-pool-size=6",
            "--spring.datasource.hikari.pool-name=morak-wallet-pool");
        var backend = new WalletDeadlockServer(context);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 18082), 0);
        var workers = Executors.newFixedThreadPool(8);
        server.setExecutor(workers);
        server.createContext("/", backend::handle);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            workers.shutdownNow();
            context.close();
            mysql.stop();
        }, "wallet-server-shutdown"));
        server.start();
        log.info("Legacy settlement reproduction server ready: http://127.0.0.1:18082");
        log.info("Isolated MySQL: 127.0.0.1:{} / morak / root / diagnostic", mysql.getMappedPort(3306));
        new CountDownLatch(1).await();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/health") && exchange.getRequestMethod().equals("GET")) {
                respond(exchange, 200, "UP");
                return;
            }
            if (!exchange.getRequestMethod().equals("POST")) {
                respond(exchange, 405, "POST required");
                return;
            }
            Map<String, Long> values = parameters(exchange);
            switch (path) {
                case "/fixtures/reset" -> {
                    reset();
                    respond(exchange, 200, lowId + "," + highId);
                }
                case "/wallet/hold" -> {
                    long member = member(values, "member");
                    wallets.hold(member, values.get("amount"), "TRADE", null);
                    respond(exchange, 200, "OK");
                }
                case "/wallet/settle" -> {
                    long buyer = member(values, "buyer");
                    long seller = member(values, "seller");
                    activeSettlements.incrementAndGet();
                    try {
                        settleTradeLegacy(buyer, seller, values.get("amount"));
                        log.info("Settlement committed: buyerId={}, sellerId={}", buyer, seller);
                        respond(exchange, 200, "OK");
                    } finally { activeSettlements.decrementAndGet(); }
                }
                default -> respond(exchange, 404, "Not found");
            }
        } catch (Exception error) {
            // 서버에서 발생한 원본 예외를 출력한다. 테스트는 HTTP 요청만 보낸다.
            log.error("Wallet request failed: {}", exchange.getRequestURI(), error);
            respond(exchange, 500, error.getMessage());
        } finally { exchange.close(); }
    }

    // 런타임 INSERT IGNORE가 있던 흐름을 복원한다. 제품 WalletService는 변경하지 않는다.
    private void settleTradeLegacy(long buyer, long seller, long amount) {
        CountDownLatch barrier = insertsFinished;
        transaction.executeWithoutResult(status -> {
            for (long member : new long[]{buyer, seller}) {
                jdbc.update("INSERT IGNORE INTO wallet(member_id,available,held,version) VALUES(?,0,0,0)", member);
            }
            // 재현을 위한 테스트 전용 타이밍 제어. S락은 MySQL의 중복 키 검사로 획득된다.
            barrier.countDown();
            try {
                if (!barrier.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Two settlement requests required");
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(error);
            }
            wallets.settleTrade(buyer, seller, amount, null);
        });
    }

    private synchronized void reset() {
        if (activeSettlements.get() != 0) throw new IllegalStateException("Settlements still running");
        transaction.executeWithoutResult(status -> {
            jdbc.update("DELETE FROM point_ledger WHERE member_id IN (?, ?)", lowId, highId);
            jdbc.update("UPDATE wallet SET available=100000, held=0 WHERE member_id IN (?, ?)", lowId, highId);
        });
        insertsFinished = new CountDownLatch(2);
    }

    private long member(Map<String, Long> values, String key) {
        long member = values.get(key);
        if (member != lowId && member != highId) throw new IllegalArgumentException("Unknown fixture member");
        return member;
    }

    private static Map<String, Long> parameters(HttpExchange exchange) {
        Map<String, Long> values = new HashMap<>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null) for (String pair : query.split("&")) {
            String[] fields = pair.split("=", 2);
            values.put(fields[0], Long.parseLong(fields[1]));
        }
        return values;
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = String.valueOf(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
