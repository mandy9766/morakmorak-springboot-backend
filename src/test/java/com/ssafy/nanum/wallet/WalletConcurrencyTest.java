package com.ssafy.nanum.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.ssafy.nanum.member.domain.Member;
import com.ssafy.nanum.member.service.MemberService;
import com.ssafy.nanum.wallet.service.WalletService;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class WalletConcurrencyTest {

	@Autowired WalletService walletService;
	@Autowired MemberService memberService;
	@Autowired PasswordEncoder passwordEncoder;
	@Autowired JdbcTemplate jdbcTemplate;
	@Autowired PlatformTransactionManager txManager;

	private long lowId;   // member_id 작은 쪽
	private long highId;  // member_id 큰 쪽

	@BeforeEach
	void setUp() {
		long a = newMemberWithWallet("dl-a", 100_000L);
		long b = newMemberWithWallet("dl-b", 100_000L);
		lowId = Math.min(a, b);
		highId = Math.max(a, b);
	}

	// ── ② BEFORE: 락 순서가 엇갈리면(settleTrade의 buyer→seller 패턴) 데드락이 난다 ──
	@Test
	void 두_트랜잭션이_지갑을_반대순서로_잠그면_데드락이_난다() throws Exception {
		AtomicInteger deadlocks = new AtomicInteger();
		CountDownLatch lockedLow = new CountDownLatch(1);
		CountDownLatch lockedHigh = new CountDownLatch(1);

		// tx1: low → high
		Runnable tx1 = lockSequence(deadlocks, lowId, lockedLow, highId, lockedHigh);
		// tx2: high → low  (반대 순서 = 데드락 유발)
		Runnable tx2 = lockSequence(deadlocks, highId, lockedHigh, lowId, lockedLow);

		runInParallel(tx1, tx2);

		printDeadlockLog(); // SHOW ENGINE INNODB STATUS → LATEST DETECTED DEADLOCK 출력

		assertThat(deadlocks.get()).isEqualTo(1); // 한쪽이 victim (MySQL 1213 → CannotAcquireLockException)
	}

	// ── ③ AFTER: 항상 member_id 오름차순으로 잠그면 데드락이 사라진다 ──
	@Test
	void 두_트랜잭션이_같은순서로_잠그면_데드락이_없다() throws Exception {
		AtomicInteger deadlocks = new AtomicInteger();
		CountDownLatch lockedLow1 = new CountDownLatch(1);
		CountDownLatch lockedLow2 = new CountDownLatch(1);

		// 둘 다 low → high (오름차순 고정)
		Runnable tx1 = lockSequence(deadlocks, lowId, lockedLow1, highId, lockedLow2);
		Runnable tx2 = lockSequence(deadlocks, lowId, lockedLow2, highId, lockedLow1);

		runInParallel(tx1, tx2);

		System.out.println();
		System.out.println("✅ [AFTER] 락 순서 member_id 오름차순 고정 → 데드락 " + deadlocks.get() + "건 (줄서기로 처리)");
		System.out.println();

		assertThat(deadlocks.get()).isZero(); // 데드락 0 — 한쪽은 잠깐 대기 후 성공(줄서기)
	}

	// settleTrade 는 내부에서 member_id 오름차순 락 → 거래 방향이 엇갈려도 데드락 0
	@Test
	void settleTrade_거래방향이_엇갈려도_데드락이_없다() throws Exception {
		AtomicInteger deadlocks = new AtomicInteger();
		prepareHeld(lowId, 1_000L);
		prepareHeld(highId, 1_000L);

		Runnable tx1 = () -> settleQuietly(deadlocks, lowId, highId);
		Runnable tx2 = () -> settleQuietly(deadlocks, highId, lowId);

		runInParallel(tx1, tx2);

		if (deadlocks.get() > 0) {
			printDeadlockLog();
		}
		assertThat(deadlocks.get()).isZero();
	}

	@Test
	void 반대_방향의_동시_정산이_모두_성공한다() {
		// 두 회원의 정산용 보류금 준비
		prepareHeld(lowId, 1_000L);
		prepareHeld(highId, 1_000L);
		assertThatCode(() -> runSimultaneously(
			// 트랜잭션 ①: lowId → highId 정산
			() -> walletService.settleTrade(lowId, highId, 1_000L, null),
			// 트랜잭션 ②: highId → lowId 정산
			() -> walletService.settleTrade(highId, lowId, 1_000L, null)
		)).doesNotThrowAnyException(); // 두 정산 모두 예외 없이 완료
	}

	// 첫 지갑 FOR UPDATE → 내 락 신호 → 상대 락 대기 → 둘째 지갑 FOR UPDATE
	private Runnable lockSequence(AtomicInteger deadlocks,
			long firstMember, CountDownLatch firstLocked,
			long secondMember, CountDownLatch waitFor) {
		return () -> {
			try {
				new TransactionTemplate(txManager).executeWithoutResult(s -> {
					selectForUpdate(firstMember);
					firstLocked.countDown();
					await(waitFor);
					selectForUpdate(secondMember); // 여기서 사이클 → 데드락
				});
			} catch (PessimisticLockingFailureException e) {
				// MySQL 1213(deadlock)은 Boot 기본 변환기에서 CannotAcquireLockException 으로 온다.
				// 두 예외의 공통 부모로 잡아 변환기 종류와 무관하게 안전하게 처리.
				deadlocks.incrementAndGet();
				System.out.println("🔴 [DEADLOCK VICTIM] " + Thread.currentThread().getName()
					+ " → " + e.getMostSpecificCause().getMessage());
			}
		};
	}

	private void settleQuietly(AtomicInteger deadlocks, long buyerId, long sellerId) {
		try {
			walletService.settleTrade(buyerId, sellerId, 1_000L, null);
		} catch (PessimisticLockingFailureException e) {
			deadlocks.incrementAndGet();
			System.out.println("🔴 [SETTLE DEADLOCK] " + Thread.currentThread().getName()
				+ " → " + e.getMostSpecificCause().getMessage());
		}
	}

	// SHOW ENGINE INNODB STATUS 의 LATEST DETECTED DEADLOCK 섹션만 잘라 출력.
	private void printDeadlockLog() {
		String divider = "═".repeat(78);
		System.out.println();
		System.out.println(divider);
		System.out.println("  InnoDB 데드락 로그 (SHOW ENGINE INNODB STATUS → LATEST DETECTED DEADLOCK)");
		System.out.println(divider);
		try {
			String block = fetchLatestDeadlock();
			System.out.println(block.isBlank() ? "  (LATEST DETECTED DEADLOCK 기록 없음)" : block);
		} catch (Exception e) {
			System.out.println("  ⚠ INNODB STATUS 조회 불가: " + e.getMessage());
			System.out.println("  → 전체 블록은 로컬 MySQL(root)에서 'SHOW ENGINE INNODB STATUS\\G' 로 확인.");
			System.out.println("  → 위 [DEADLOCK VICTIM] 메시지(1213)가 테스트에서 자동 재현된 데드락 증거.");
		}
		System.out.println(divider);
		System.out.println();
	}

	// SHOW ENGINE INNODB STATUS 는 PROCESS 권한 필요 → 앱 계정 대신 컨테이너 root 로 조회.
	// (Testcontainers MySQL 기본 root 비밀번호는 datasource 비밀번호와 동일한 "test")
	private String fetchLatestDeadlock() throws Exception {
		String url;
		try (Connection c = jdbcTemplate.getDataSource().getConnection()) {
			url = c.getMetaData().getURL();
		}
		try (Connection root = DriverManager.getConnection(url, "root", "test");
				Statement st = root.createStatement();
				ResultSet rs = st.executeQuery("SHOW ENGINE INNODB STATUS")) {
			if (!rs.next()) {
				return "";
			}
			String status = rs.getString("Status");
			int start = status.indexOf("LATEST DETECTED DEADLOCK");
			if (start < 0) {
				return "";
			}
			int end = status.indexOf("TRANSACTIONS", start);
			return status.substring(start, end < 0 ? status.length() : end).trim();
		}
	}

	private void selectForUpdate(long memberId) {
		jdbcTemplate.queryForObject(
			"SELECT member_id FROM wallet WHERE member_id = ? FOR UPDATE",
			Long.class, memberId);
	}

	private void prepareHeld(long memberId, long amount) {
		jdbcTemplate.update("UPDATE wallet SET available = available - ?, held = held + ? WHERE member_id = ?",
			amount, amount, memberId);
	}

	private void runSimultaneously(Runnable task1, Runnable task2) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		try {
			var first = executor.submit(() -> {
				ready.countDown();
				start.await();
				task1.run();
				return null;
			});
			var second = executor.submit(() -> {
				ready.countDown();
				start.await();
				task2.run();
				return null;
			});
			assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
			start.countDown();
			first.get(10, TimeUnit.SECONDS);
			second.get(10, TimeUnit.SECONDS);
		} finally {
			start.countDown();
			executor.shutdownNow();
		}
	}

	private void runInParallel(Runnable t1, Runnable t2) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			var f1 = pool.submit(t1);
			var f2 = pool.submit(t2);
			f1.get(10, TimeUnit.SECONDS);
			f2.get(10, TimeUnit.SECONDS);
		} finally {
			pool.shutdownNow();
		}
	}

	private void await(CountDownLatch latch) {
		try {
			latch.await(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private long newMemberWithWallet(String prefix, long balance) {
		Member m = memberService.create(
			prefix + "-" + System.nanoTime() + "@example.com",
			passwordEncoder.encode("password123"),
			prefix + "-" + System.nanoTime());
		jdbcTemplate.update("UPDATE wallet SET available = ? WHERE member_id = ?", balance, m.getMemberId());
		return m.getMemberId();
	}
}
