package com.ssafy.nanum.wallet.diagnostic;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.wallet.domain.PointLedger;
import com.ssafy.nanum.wallet.repository.PointLedgerMapper;
import com.ssafy.nanum.wallet.repository.WalletMapper;
import com.ssafy.nanum.wallet.service.WalletService;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Local replay of the historical settlement SQL; only the fixed stage calls today's service. */
@SpringBootTest(classes = WalletLockUpgradeCaptureTest.WalletTestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.config.import=", "spring.application.name=morak",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.datasource.hikari.maximum-pool-size=6", "spring.datasource.hikari.minimum-idle=4",
        "spring.datasource.hikari.pool-name=morak-wallet-pool", "logging.level.root=WARN"
    })
@ActiveProfiles({"test", "wallet-deadlock-capture"})
@EnabledIfEnvironmentVariable(named = "MORAK_WALLET_DEADLOCK_CAPTURE", matches = "true")
@Tag("diagnostic")
@Testcontainers
class WalletLockUpgradeCaptureTest {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.13")
        .withDatabaseName("morak").withUsername("morak").withPassword("diagnostic")
        .withEnv("MYSQL_ROOT_HOST", "%")
        .withCommand("--performance-schema=ON", "--innodb-print-all-deadlocks=ON", "--max-connections=50");
    static { MYSQL.setPortBindings(List.of("127.0.0.1:13308:3306")); }

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }
    @Autowired MemberService members;
    @Autowired WalletService wallets;
    @Autowired WalletMapper walletMapper;
    @Autowired PointLedgerMapper ledgerMapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @Autowired ObjectMapper json;
    private Path output;
    private long memberA;
    private long memberB;
    private Map<String, Object> initialChecksums;
    private final List<Map<String, Object>> results = new ArrayList<>();

    @Test void replayThreeSettlementVariantsAndServeCaptureCommands() throws Exception {
        output = Path.of(System.getenv("WALLET_DEADLOCK_OUTPUT")).toAbsolutePath();
        Files.createDirectories(output);
        Member a = members.create("wallet-a@morak.example", "local-fixture-hash", "wallet-A");
        Member b = members.create("wallet-b@morak.example", "local-fixture-hash", "wallet-B");
        memberA = a.getMemberId(); memberB = b.getMemberId();
        assertThat(memberA).isLessThan(memberB);
        for (long member : List.of(memberA, memberB)) {
            wallets.deposit(member, 100_000L, "DIAGNOSTIC", member);
            wallets.hold(member, 10_000L, "DIAGNOSTIC", member);
        }
        var dump = MYSQL.execInContainer("mysqldump", "-uroot", "-p" + MYSQL.getPassword(),
            "--single-transaction", "--no-tablespaces", "--set-gtid-purged=OFF",
            "--result-file=/tmp/morak-wallet-initial.sql", MYSQL.getDatabaseName());
        assertThat(dump.getExitCode()).as("fixture snapshot: %s", dump.getStderr()).isZero();
        MYSQL.copyFileFromContainer("/tmp/morak-wallet-initial.sql", output.resolve("initial.sql").toString());
        initialChecksums = checksums();
        write(output.resolve("initial-state.json"), Map.of("checksums", initialChecksums, "wallets", walletRows()));
        write(output.resolve("connection.json"), Map.of("host", "127.0.0.1", "port", MYSQL.getMappedPort(3306),
            "database", MYSQL.getDatabaseName(), "username", "root", "password", MYSQL.getPassword()));
        write(output.resolve("environment.json"), Map.ofEntries(
            Map.entry("serverPid", ProcessHandle.current().pid()), Map.entry("mysqlContainerId", MYSQL.getContainerId()),
            Map.entry("mysqlImage", MYSQL.getDockerImageName()), Map.entry("mysql", query("SELECT VERSION() AS version, @@transaction_isolation AS transaction_isolation")),
            Map.entry("memberA", memberA), Map.entry("memberB", memberB), Map.entry("amount", 1000),
            Map.entry("initialAvailable", 90_000), Map.entry("initialHeld", 10_000),
            Map.entry("java", System.getProperty("java.version")), Map.entry("os", System.getProperty("os.name")),
            Map.entry("scenario", "Two opposite-direction wallet settlements; NOT an auction HTTP load test"),
            Map.entry("legacy", "Test-only reconstruction: duplicate INSERT IGNORE -> wallet FOR UPDATE -> settlement and ledgers"),
            Map.entry("fixed", "Actual WalletService.settleTrade, inside diagnostic transaction only for synchronized entry"),
            Map.entry("synchronization", "Latches in test code; no SELECT FOR SHARE, SQL SLEEP, or production delays")));
        System.out.println("MORAK wallet diagnostic ready. MySQL 127.0.0.1:13308 / morak / root / diagnostic");
        publish("idle", "", "");
        if (Boolean.parseBoolean(System.getenv().getOrDefault("WALLET_DEADLOCK_VERIFY_ONLY", "false"))) {
            int repeats = Integer.parseInt(System.getenv().getOrDefault("WALLET_DEADLOCK_REPEATS", "3"));
            for (int repeat = 1; repeat <= repeats; repeat++) {
                for (String mode : List.of("baseline", "ordered", "fixed")) run(mode + "-verify-" + repeat, mode, false);
            }
            publish("finished", "verification", "");
            return;
        }
        Instant expires = Instant.now().plusSeconds(6 * 3600);
        String lastCommand = "";
        while (Instant.now().isBefore(expires)) {
            Path commandFile = output.resolve("command.json");
            if (!Files.exists(commandFile)) { TimeUnit.MILLISECONDS.sleep(200); continue; }
            var command = json.readTree(Files.readString(commandFile));
            String id = command.path("id").asText();
            if (id.equals(lastCommand)) { TimeUnit.MILLISECONDS.sleep(200); continue; }
            lastCommand = id;
            if (command.path("action").asText().equals("finish")) { publish("finished", id, ""); return; }
            String mode = command.path("mode").asText();
            if (!id.matches("[a-zA-Z0-9-]+") || !List.of("baseline", "ordered", "fixed").contains(mode))
                throw new IllegalArgumentException("Invalid run id/mode");
            try { run(id, mode, command.path("capture").asBoolean(false)); }
            catch (Exception | AssertionError error) {
                write(output.resolve("failure.json"), Map.of("id", id, "error", error.toString()));
                publish("error", id, mode);
                throw error;
            }
        }
        throw new IllegalStateException("Capture session expired after six hours");
    }

    private void run(String id, String mode, boolean capture) throws Exception {
        Path directory = Files.createDirectories(output.resolve(id));
        publish("resetting", id, mode);
        var restore = MYSQL.execInContainer("mysql", "-uroot", "-p" + MYSQL.getPassword(), MYSQL.getDatabaseName(),
            "-e", "source /tmp/morak-wallet-initial.sql");
        assertThat(restore.getExitCode()).as("restore: %s", restore.getStderr()).isZero();
        assertThat(checksums()).as("identical initial rows in all tables").isEqualTo(initialChecksums);
        write(directory.resolve("initial-state.json"), Map.of("checksumsMatch", true, "checksums", checksums(), "wallets", walletRows()));
        long deadlocksBefore = deadlockCounter();
        Instant startedAt = Instant.now();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch first = new CountDownLatch(1);
        CountDownLatch second = new CountDownLatch(1);
        Map<String, Long> connectionIds = new ConcurrentHashMap<>();
        var workers = Executors.newFixedThreadPool(2);
        List<Future<Map<String, Object>>> futures = new ArrayList<>();
        try {
            futures.add(workers.submit(() -> transaction(directory, mode, "T1", memberB, memberA, ready, first, connectionIds)));
            futures.add(workers.submit(() -> transaction(directory, mode, "T2", memberA, memberB, ready, second, connectionIds)));
            assertThat(ready.await(30, TimeUnit.SECONDS)).as("both transactions reached their observation point").isTrue();
            write(directory.resolve("connections.json"), connectionIds);
            if (!mode.equals("fixed")) {
                List<Map<String, Object>> held = snapshot(directory, "shared");
                long sharedCount = held.stream().filter(r -> r.get("LOCK_STATUS").equals("GRANTED")
                    && r.get("LOCK_MODE").toString().startsWith("S")).count();
                assertThat(sharedCount).as("duplicate INSERT IGNORE really acquired four shared record locks").isEqualTo(4);
                publish("shared-locks", id, mode);
                if (capture) awaitStep(directory.resolve("advance-shared.signal"));
                first.countDown();
                Instant deadline = Instant.now().plusSeconds(10);
                List<Map<String, Object>> waiting;
                do { waiting = recordLocks(); if (waiting.stream().anyMatch(r -> r.get("LOCK_STATUS").equals("WAITING"))) break;
                    TimeUnit.MILLISECONDS.sleep(25);
                } while (Instant.now().isBefore(deadline));
                assertThat(waiting.stream().anyMatch(r -> r.get("LOCK_STATUS").equals("WAITING")
                    && r.get("LOCK_MODE").toString().startsWith("X"))).as("first transaction is waiting for its X lock").isTrue();
                snapshot(directory, "upgrade-wait");
                publish("upgrade-wait", id, mode);
                if (capture) awaitStep(directory.resolve("advance-upgrade.signal"));
                second.countDown();
            } else {
                List<Map<String, Object>> held = snapshot(directory, "before-fixed");
                assertThat(held).as("fixed stage has no runtime wallet creation/shared wallet locks").isEmpty();
                publish("ready", id, mode);
                if (capture) awaitStep(directory.resolve("execute.signal"));
                first.countDown(); second.countDown();
            }
            List<Map<String, Object>> outcomes = new ArrayList<>();
            for (var future : futures) outcomes.add(future.get(20, TimeUnit.SECONDS));
            long committed = outcomes.stream().filter(r -> r.get("outcome").equals("COMMITTED")).count();
            long deadlocks = outcomes.stream().filter(r -> r.get("outcome").equals("DEADLOCK")).count();
            long unexpected = outcomes.size() - committed - deadlocks;
            long deadlockDelta = deadlockCounter() - deadlocksBefore;
            String status = innodbStatus();
            Files.writeString(directory.resolve("innodb-status.txt"), status);
            String latest = latestDeadlock(status);
            Files.writeString(directory.resolve("latest-deadlock.txt"), latest);
            Files.writeString(directory.resolve("mysql-container.log"), MYSQL.getLogs());
            snapshot(directory, "after");
            Map<String, Object> integrity = integrity(committed, mode.equals("fixed"));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", id); result.put("mode", mode); result.put("startedAt", startedAt.toString());
            result.put("finishedAt", Instant.now().toString()); result.put("capturePauses", capture);
            result.put("initialChecksumsMatch", true); result.put("concurrentTransactions", 2);
            result.put("committed", committed); result.put("deadlocks", deadlocks); result.put("unexpectedErrors", unexpected);
            result.put("innodbDeadlocksBefore", deadlocksBefore); result.put("innodbDeadlocksDelta", deadlockDelta);
            result.put("outcomes", outcomes); result.put("integrity", integrity);
            result.put("implementation", mode.equals("fixed") ? "WalletService.settleTrade" : "test-only historical SQL reconstruction");
            result.put("latestDeadlockMayBeFromEarlierRun", mode.equals("fixed"));
            write(directory.resolve("summary.json"), result);
            results.add(result); write(output.resolve("summary.json"), results);
            System.out.printf(Locale.ROOT, "MORAK %s | committed=%d deadlocks=%d unexpected=%d newInnoDBDeadlocks=%d%n",
                mode, committed, deadlocks, unexpected, deadlockDelta);
            assertThat(unexpected).isZero();
            assertThat(deadlocks).isEqualTo(mode.equals("fixed") ? 0 : 1);
            assertThat(deadlockDelta).isEqualTo(deadlocks);
            assertThat(committed).isEqualTo(mode.equals("fixed") ? 2 : 1);
            assertThat(integrity.get("valid")).isEqualTo(true);
            if (!mode.equals("fixed")) {
                String normalized = latest.toLowerCase(Locale.ROOT).replace("lock_mode", "lock mode");
                assertThat(normalized).contains("wallet", "lock mode s", "lock mode x", "waiting");
                assertThat(outcomes.stream().filter(r -> r.get("outcome").equals("DEADLOCK"))).allSatisfy(r -> {
                    assertThat(r.get("errorCode")).isEqualTo(1213);
                    assertThat(r.get("sqlState")).isEqualTo("40001");
                });
            }
            publish("complete", id, mode);
        } finally {
            first.countDown(); second.countDown();
            workers.shutdown();
            if (!workers.awaitTermination(20, TimeUnit.SECONDS)) workers.shutdownNow();
        }
    }

    private Map<String, Object> transaction(Path directory, String mode, String label, long buyer, long seller,
            CountDownLatch ready, CountDownLatch proceed, Map<String, Long> connectionIds) {
        Thread.currentThread().setName("morak-wallet-" + label);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("transaction", label); result.put("buyerId", buyer); result.put("sellerId", seller);
        TransactionTemplate template = new TransactionTemplate(transactions);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        try {
            template.executeWithoutResult(transaction -> {
                long connection = jdbc.queryForObject("SELECT CONNECTION_ID()", Long.class);
                connectionIds.put(label, connection); result.put("mysqlConnectionId", connection);
                jdbc.execute("SET SESSION innodb_lock_wait_timeout=600");
                if (!mode.equals("fixed")) {
                    for (long member : List.of(buyer, seller)) {
                        trace(directory, label, connection, "INSERT IGNORE INTO wallet(member_id,available,held,version) VALUES(" + member + ",0,0,0)");
                        int inserted = jdbc.update("INSERT IGNORE INTO wallet(member_id,available,held,version) VALUES(?,0,0,0)", member);
                        assertThat(inserted).as("both wallets already existed").isZero();
                    }
                }
                ready.countDown();
                awaitGate(proceed);
                if (mode.equals("fixed")) {
                    trace(directory, label, connection, "CALL actual WalletService.settleTrade(" + buyer + "," + seller + ",1000,null)");
                    wallets.settleTrade(buyer, seller, 1000L, null);
                } else {
                    long first = mode.equals("ordered") ? Math.min(buyer, seller) : buyer;
                    long second = mode.equals("ordered") ? Math.max(buyer, seller) : seller;
                    for (long member : List.of(first, second)) {
                        trace(directory, label, connection, "SELECT ... FROM wallet WHERE member_id=" + member + " FOR UPDATE");
                        assertThat(walletMapper.findByMemberIdForUpdate(member)).isPresent();
                    }
                    assertThat(walletMapper.settleToSeller(buyer, seller, 1000L)).isEqualTo(2);
                    ledgerMapper.insert(PointLedger.create(buyer, PointLedger.Type.SETTLE, 1000L, "TRADE", null));
                    ledgerMapper.insert(PointLedger.create(seller, PointLedger.Type.SETTLE, 1000L, "TRADE", null));
                }
            });
            result.put("outcome", "COMMITTED");
        } catch (Throwable error) {
            SQLException sql = null;
            for (Throwable cause = error; cause != null; cause = cause.getCause()) if (cause instanceof SQLException e) { sql = e; break; }
            result.put("outcome", sql != null && sql.getErrorCode() == 1213 ? "DEADLOCK" : "ERROR");
            result.put("errorCode", sql == null ? -1 : sql.getErrorCode());
            result.put("sqlState", sql == null || sql.getSQLState() == null ? "" : sql.getSQLState());
            result.put("message", sql == null ? error.toString() : sql.getMessage());
            StringWriter stack = new StringWriter(); error.printStackTrace(new PrintWriter(stack));
            try { Files.writeString(directory.resolve(label + "-error.log"), stack.toString()); }
            catch (Exception io) { throw new IllegalStateException("Cannot preserve native exception", io); }
            System.err.printf("MORAK %s %s | SQLState=%s ErrorCode=%s%n", mode, label, result.get("sqlState"), result.get("errorCode"));
            error.printStackTrace(System.err);
        }
        return result;
    }

    private synchronized void trace(Path directory, String label, long connection, String operation) {
        try { Files.writeString(directory.resolve("sql-events.jsonl"), json.writeValueAsString(Map.of("at", Instant.now().toString(),
            "transaction", label, "mysqlConnectionId", connection, "operation", operation)) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    private void awaitGate(CountDownLatch gate) {
        try { if (!gate.await(6, TimeUnit.MINUTES)) throw new IllegalStateException("Capture gate timed out"); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
    }
    private void awaitStep(Path signal) throws Exception {
        Instant deadline = Instant.now().plusSeconds(300);
        while (!Files.exists(signal)) {
            if (Instant.now().isAfter(deadline)) throw new IllegalStateException("Capture step timed out: " + signal.getFileName());
            TimeUnit.MILLISECONDS.sleep(200);
        }
    }
    private Map<String, Object> integrity(long committed, boolean fixed) throws Exception {
        List<Map<String, Object>> rows = walletRows();
        long available = 0, held = 0;
        boolean valid = true;
        for (var row : rows) {
            long a = ((Number) row.get("available")).longValue(), h = ((Number) row.get("held")).longValue();
            available += a; held += h; valid &= a >= 0 && h >= 0;
            if (fixed) valid &= a == 91_000 && h == 9_000;
        }
        long ledgerCount = ((Number) query("SELECT COUNT(*) AS n FROM point_ledger WHERE type='SETTLE'").get(0).get("n")).longValue();
        valid &= rows.size() == 2 && available == 180_000 + 1000 * committed && held == 20_000 - 1000 * committed && ledgerCount == 2 * committed;
        return Map.of("valid", valid, "wallets", rows, "totalPoints", available + held, "settlementLedgerRows", ledgerCount);
    }
    private List<Map<String, Object>> walletRows() throws Exception { return query("SELECT member_id,available,held,version FROM wallet WHERE member_id IN (" + memberA + "," + memberB + ") ORDER BY member_id"); }
    private List<Map<String, Object>> recordLocks() throws Exception {
        return query("SELECT ENGINE_TRANSACTION_ID,THREAD_ID,INDEX_NAME,LOCK_TYPE,LOCK_MODE,LOCK_STATUS,LOCK_DATA FROM performance_schema.data_locks WHERE OBJECT_SCHEMA='morak' AND OBJECT_NAME='wallet' AND LOCK_TYPE='RECORD' ORDER BY LOCK_DATA,ENGINE_TRANSACTION_ID,LOCK_STATUS");
    }
    private List<Map<String, Object>> snapshot(Path directory, String stage) throws Exception {
        var locks = recordLocks();
        write(directory.resolve(stage + "-locks.json"), locks);
        write(directory.resolve(stage + "-waits.json"), query("SELECT * FROM performance_schema.data_lock_waits"));
        write(directory.resolve(stage + "-processlist.json"), query("SHOW FULL PROCESSLIST"));
        write(directory.resolve(stage + "-transactions.json"), query("SELECT trx_id,trx_state,trx_mysql_thread_id,trx_query FROM information_schema.innodb_trx"));
        return locks;
    }
    private long deadlockCounter() throws Exception { return ((Number) query("SELECT `COUNT` AS deadlocks FROM information_schema.innodb_metrics WHERE NAME='lock_deadlocks'").get(0).get("deadlocks")).longValue(); }
    private String innodbStatus() throws Exception { return query("SHOW ENGINE INNODB STATUS").get(0).get("Status").toString(); }
    private String latestDeadlock(String status) {
        int start = status.indexOf("LATEST DETECTED DEADLOCK");
        if (start < 0) return "";
        int end = status.indexOf("TRANSACTIONS", start);
        return status.substring(start, end < 0 ? status.length() : end);
    }
    private Map<String, Object> checksums() throws Exception {
        Map<String, Object> result = new LinkedHashMap<>();
        for (var table : query("SHOW TABLES")) {
            String name = table.values().iterator().next().toString();
            result.put(name, query("CHECKSUM TABLE `" + name + "` EXTENDED").get(0).get("Checksum"));
        }
        return result;
    }
    private List<Map<String, Object>> query(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
             Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (ResultSet rs = statement.executeQuery(sql)) {
                List<Map<String, Object>> result = new ArrayList<>();
                var metadata = rs.getMetaData();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= metadata.getColumnCount(); i++) row.put(metadata.getColumnLabel(i), rs.getObject(i));
                    result.add(row);
                }
                return result;
            }
        }
    }
    private void publish(String phase, String id, String mode) throws Exception {
        write(output.resolve("control.json"), Map.of("phase", phase, "id", id, "mode", mode, "at", Instant.now().toString()));
        System.out.println("MORAK wallet " + phase + " " + id);
    }
    private void write(Path target, Object value) throws Exception {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(temp, json.writerWithDefaultPrettyPrinter().writeValueAsString(value));
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("wallet-deadlock-capture")
    @EnableAutoConfiguration
    @Import({MemberService.class, WalletService.class})
    @MapperScan({"com.ssafy.nanum.member.repository", "com.ssafy.nanum.wallet.repository"})
    static class WalletTestApplication {
        @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
        @Bean ObjectMapper evidenceObjectMapper() { return new ObjectMapper(); }
    }
}
