package com.ssafy.nanum.wallet.diagnostic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.wallet.service.WalletService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** 기존 런타임 지갑 생성 흐름을 복원한 재현 테스트. 실행하면 실제 데드락으로 실패한다. */
@SpringBootTest(classes = WalletLockUpgradeCaptureTest.WalletTestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.config.import=", "spring.application.name=morak",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.datasource.hikari.maximum-pool-size=4", "logging.level.root=WARN"
    })
@ActiveProfiles({"test", "wallet-deadlock-capture"})
@EnabledIfEnvironmentVariable(named = "MORAK_WALLET_DEADLOCK_REPRODUCE", matches = "true")
@Testcontainers
class WalletSettlementDeadlockReproductionTest {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.13")
        .withDatabaseName("morak").withUsername("morak").withPassword("diagnostic")
        .withEnv("MYSQL_ROOT_HOST", "%")
        .withCommand("--innodb-print-all-deadlocks=ON");

    @DynamicPropertySource static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", MYSQL::getJdbcUrl);
        properties.add("spring.datasource.username", MYSQL::getUsername);
        properties.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired MemberService members;
    @Autowired WalletService currentWalletService;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    private LegacyWalletService legacyWalletService;
    private long lowId;
    private long highId;

    @BeforeEach void setUp() {
        lowId = members.create("replay-a@morak.example", "fixture", "replay-A").getMemberId();
        highId = members.create("replay-b@morak.example", "fixture", "replay-B").getMemberId();
        assertThat(lowId).isLessThan(highId);
        jdbc.update("UPDATE wallet SET available=100000, held=0 WHERE member_id IN (?, ?)", lowId, highId);
        legacyWalletService = new LegacyWalletService();
    }

    @Test
    void 반대_방향의_동시_정산이_모두_성공한다() {
        prepareHeld(lowId, 1_000L);
        prepareHeld(highId, 1_000L);

        assertThatCode(() -> runSimultaneously(
            // 트랜잭션 ①: lowId → highId 정산
            () -> legacyWalletService.settleTrade(lowId, highId, 1_000L, null),

            // 트랜잭션 ②: highId → lowId 정산
            () -> legacyWalletService.settleTrade(highId, lowId, 1_000L, null)
        )).doesNotThrowAnyException();
    }

    // 제품 코드 변경 없이, 제거된 INSERT IGNORE를 같은 정산 트랜잭션 앞에 복원한다.
    private class LegacyWalletService {
        private final CountDownLatch insertsFinished = new CountDownLatch(2);

        void settleTrade(long buyer, long seller, long amount, Long tradeId) {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                for (long member : new long[]{buyer, seller}) {
                    int inserted = jdbc.update(
                        "INSERT IGNORE INTO wallet(member_id,available,held,version) VALUES(?,0,0,0)", member);
                    assertThat(inserted).as("이미 존재하는 지갑의 중복 키 검사").isZero();
                }
                // 테스트에서만 타이밍 제어: 두 트랜잭션이 실제 S락을 획득한 뒤 X락 요청.
                insertsFinished.countDown();
                await(insertsFinished);
                // REQUIRED 전파로 같은 트랜잭션에 참여. X락은 member_id 오름차순이다.
                currentWalletService.settleTrade(buyer, seller, amount, tradeId);
            });
        }
    }

    private void prepareHeld(long member, long amount) {
        jdbc.update("UPDATE wallet SET available=available-?, held=held+? WHERE member_id=?", amount, amount, member);
    }

    private void runSimultaneously(Runnable firstTask, Runnable secondTask) throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> { await(start); firstTask.run(); });
            var second = executor.submit(() -> { await(start); secondTask.run(); });
            start.countDown();
            ExecutionException failure = null;
            for (var future : java.util.List.of(first, second)) {
                try { future.get(15, TimeUnit.SECONDS); }
                catch (ExecutionException error) { if (failure == null) failure = error; }
            }
            if (failure != null) {
                preserveEvidence(failure.getCause());
                throw failure;
            }
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private void preserveEvidence(Throwable error) throws Exception {
        Path directory = Path.of(System.getenv("WALLET_DEADLOCK_REPRODUCTION_OUTPUT"));
        Files.createDirectories(directory);
        var stack = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(stack));
        Files.writeString(directory.resolve("exception.log"), stack.toString());
        // 원본 예외를 콘솔에도 출력한다. 메시지를 만들어서 던지지 않는다.
        error.printStackTrace(System.err);
        try (var connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
             var statement = connection.createStatement();
             var result = statement.executeQuery("SHOW ENGINE INNODB STATUS")) {
            if (result.next()) Files.writeString(directory.resolve("innodb-status.txt"), result.getString("Status"));
        }
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException sql) {
                Files.writeString(directory.resolve("mysql-error.txt"),
                    "ErrorCode=" + sql.getErrorCode() + "\nSQLState=" + sql.getSQLState() + "\n" + sql.getMessage());
                break;
            }
        }
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Test synchronization timed out");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(error);
        }
    }
}
