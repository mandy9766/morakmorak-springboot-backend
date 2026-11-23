# Sprint W-B.1 구현 스펙 — 다중 지갑 락 순서 고정(데드락 방지)

> 작성: 2026-06-19 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 백엔드 `Sprint W-B.1` (W-A 스펙에서 "최태선 W-B 직접" 으로 보류했던 항목 중 **데드락만** Codex 위임)
> 근거 코드: `src/main/java/com/ssafy/nanum/wallet/service/WalletService.java` (`settleTrade`)
> 근거 규칙: CLAUDE.md §7(결제 에스크로 락), §12(결제 동시성 — 동일 거래 동시 완료 시 SETTLED 단 1건)
> 재현/배경: `study/wallet-deadlock-innodb-log-읽기.html`, `src/test/java/com/ssafy/nanum/wallet/WalletConcurrencyTest.java`

---

## 0. 범위 — 반드시 지킬 것

### ✅ 이 스펙(W-B.1)에서 구현
- `WalletService`에서 **2개 이상 지갑을 한 트랜잭션에서 잠글 때 항상 member_id 오름차순으로 락**하도록 순서 고정.
- 현재 해당되는 곳은 `settleTrade` **단 한 곳**(2개 지갑 락). hold/holdBuyNow/release/deposit 은 단일 지갑이라 대상 아님.
- 락 정렬을 **재사용 헬퍼**로 추출해, 앞으로 다중 지갑 연산이 생겨도 같은 순서를 강제할 수 있게 한다.

### ❌ 절대 손대지 말 것 (최태선이 직접 — 포트폴리오용)
- **오버드로 방지(원자 조건부 UPDATE, `WHERE available >= amount`)** — `deduct`/`hold` 로직 그대로 둔다. 건드리지 말 것.
- **멱등성(`point_ledger.ref_key` UNIQUE / 중복검사)** — 손대지 말 것.
- **Redis / 부하 최적화 / 낙관적 락(version)** — 일절 없음.
- **`settleToSeller` 등 Mapper SQL의 인자 순서·UPDATE 내용** — 변경 금지. 데드락은 *락(FOR UPDATE) 획득 순서*에서만 결정되므로, UPDATE/INSERT 인자 순서는 그대로 둔다.
- `WalletConcurrencyTest`의 기존 두 테스트(`두_트랜잭션이_..._데드락이_난다/없다`) — **수정·삭제 금지**(최태선 자료). 새 테스트는 **추가만**.

### 공통 설계
- wallet 은 **단순 도메인(계층형)**: `controller / service / repository / domain / dto`.
- 트랜잭션 경계는 기존대로 `settleTrade` 의 `@Transactional` 한 개. 새 트랜잭션 만들지 말 것.
- 예외/에러 포맷 기존 유지(`BusinessException` + `ErrorCode.WALLET_NOT_FOUND`).
- 주석은 WHY만(왜 오름차순인지). WHAT 주석 금지.

---

## T01 — `WalletService`: 락 순서 고정 헬퍼 추출 + `settleTrade` 적용

파일: `src/main/java/com/ssafy/nanum/wallet/service/WalletService.java`

### 변경 전 (현재)
```java
@Transactional
public void settleTrade(Long buyerId, Long sellerId, Long amount, Long tradeId) {
    validateAmount(amount);
    ensureWallet(buyerId);
    ensureWallet(sellerId);
    walletMapper.findByMemberIdForUpdate(buyerId)
        .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
    walletMapper.findByMemberIdForUpdate(sellerId)
        .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
    ensureUpdated(walletMapper.settleToSeller(buyerId, sellerId, amount));
    insertLedger(buyerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
    insertLedger(sellerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
}
```

### 변경 후 (목표)
```java
@Transactional
public void settleTrade(Long buyerId, Long sellerId, Long amount, Long tradeId) {
    validateAmount(amount);
    ensureWallet(buyerId);
    ensureWallet(sellerId);
    // 데드락 방지: 거래 방향(buyer/seller)과 무관하게 항상 member_id 오름차순으로 락
    lockWalletsInOrder(buyerId, sellerId);
    ensureUpdated(walletMapper.settleToSeller(buyerId, sellerId, amount));
    insertLedger(buyerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
    insertLedger(sellerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
}

// 두 지갑을 함께 잠글 때 항상 member_id 오름차순 — 락 순서를 고정해 사이클(데드락) 차단
private void lockWalletsInOrder(Long memberIdA, Long memberIdB) {
    long first = Math.min(memberIdA, memberIdB);
    long second = Math.max(memberIdA, memberIdB);
    lockWallet(first);
    lockWallet(second);
}

private void lockWallet(long memberId) {
    walletMapper.findByMemberIdForUpdate(memberId)
        .orElseThrow(() -> new BusinessException(ErrorCode.WALLET_NOT_FOUND));
}
```

### 제약
- `ensureWallet(buyerId/sellerId)` 호출 순서는 그대로(락이 아니라 INSERT IGNORE 라 데드락과 무관, 단 락 획득 *이전*에 두 행이 모두 존재해야 함).
- `settleToSeller(buyerId, sellerId, amount)` 인자 순서 그대로.
- 같은 회원이 buyer=seller 인 경우는 없다고 가정(거래 불변식). 방어 코드 추가하지 말 것(범위 밖).
- 다른 메서드(hold/release/deposit)는 단일 지갑이므로 **수정하지 말 것**.

---

## T02 — 검증 테스트 추가 (기존 테스트는 건드리지 말 것)

파일: `src/test/java/com/ssafy/nanum/wallet/WalletConcurrencyTest.java` (메서드 **추가만**)

`settleTrade` 를 **반대 방향으로 동시에** 호출해도 데드락이 나지 않음을 증명한다.

```java
// settleTrade 는 내부에서 member_id 오름차순 락 → 거래 방향이 엇갈려도 데드락 0
@Test
void settleTrade_거래방향이_엇갈려도_데드락이_없다() throws Exception {
    AtomicInteger deadlocks = new AtomicInteger();

    // 거래 A: buyer=low, seller=high  /  거래 B: buyer=high, seller=low (방향 반대)
    Runnable a = () -> settleQuietly(deadlocks, /*buyer*/ lowId,  /*seller*/ highId);
    Runnable b = () -> settleQuietly(deadlocks, /*buyer*/ highId, /*seller*/ lowId);

    runInParallel(a, b);

    assertThat(deadlocks.get()).isZero();
}

private void settleQuietly(AtomicInteger deadlocks, long buyerId, long sellerId) {
    try {
        walletService.settleTrade(buyerId, sellerId, 1_000L, null);
    } catch (PessimisticLockingFailureException e) {
        deadlocks.incrementAndGet();
    }
}
```

### 주의 (Codex가 맞춰야 할 것)
- `setUp()` 의 `lowId/highId` 회원·지갑이 이미 생성돼 있음(잔액 10만). `settleTrade(buyer, seller, 1000, null)` 가 정상 동작하도록, 두 지갑 모두 **held ≥ 1000** 이어야 할 수 있다(`settleToSeller` 가 buyer의 held 를 차감). **테스트 안에서** buyer 쪽 held 를 먼저 만들어 두거나(예: `walletService.hold(...)` 또는 직접 UPDATE) settle 금액을 보유 상태에 맞춰라. **운영 코드(WalletService)로 우회하지 말고 테스트 픽스처에서 해결.**
- `tradeId` 는 `null` 허용 여부 확인: `insertLedger` 의 `refId` 가 null 가능해야 함(현재 `point_ledger.ref_id` NULL 허용). null 불가면 임의 tradeId 사용.
- 이 테스트의 목적은 **데드락 0 확인**이지 정산 금액 검증이 아니다. 금액/원장 단언은 넣지 말 것(범위 밖, 최태선 담당).
- 기존 import(`PessimisticLockingFailureException`, `AtomicInteger`, `runInParallel`) 재사용.

---

## 3. 완료 기준 (DoD) — Codex 자가 확인

```
[ ] settleTrade 가 lockWalletsInOrder 를 통해 member_id 오름차순으로만 FOR UPDATE 한다.
[ ] hold/holdBuyNow/release/deposit 등 단일 지갑 메서드는 변경되지 않았다.
[ ] settleToSeller Mapper SQL/인자 순서는 변경되지 않았다.
[ ] 오버드로/멱등성/Redis 관련 코드는 일절 추가하지 않았다.
[ ] WalletConcurrencyTest 의 기존 두 테스트는 그대로다(추가만 했다).
[ ] ./gradlew test --tests "com.ssafy.nanum.wallet.WalletConcurrencyTest" 가 통과한다.
    - 기존: 반대순서_데드락(=1), 같은순서_데드락없음(=0)
    - 신규: settleTrade_거래방향_엇갈려도_데드락없음(=0)
[ ] ./gradlew compileJava compileTestJava 통과.
```

검증 명령(이 환경은 macOS):
```bash
./gradlew test --tests "com.ssafy.nanum.wallet.WalletConcurrencyTest"
```

---

## 4. 리뷰 포인트 (nanum-review 패스에서 확인)
- 락은 **member_id 기준 전역 순서**로만 결정되는가(거래/도메인 무관)?
- 향후 다중 지갑 연산(예: 거래 취소 환불이 양쪽 지갑을 건드리게 바뀔 경우)도 `lockWalletsInOrder` 를 재사용하도록 가이드돼 있는가?
- `docs/code-graph.md` payment/wallet 앵커에 "settleTrade 락 순서 = member_id ASC" 한 줄 반영 필요.
