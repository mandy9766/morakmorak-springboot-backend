# Sprint Spec — 경매 마감 처리량 벤치마크 하네스 (STEP 1 베이스라인)

> **목적**: 정확성 단언(assert) 테스트가 아니라 **시간 측정용 하네스**.
> 현재 **순차** 마감 로직의 실행 시간을 마감 대상 건수 N별로 재서, "순차는 N에 비례해 선형 증가"를 숫자로 확보한다.
> STEP 3에서 **병렬 버전을 같은 하네스로 재측정**해 before/after를 비교할 수 있게 구조화한다.
>
> **이 스펙은 Codex 구현용.** 기획자(Claude)는 코드를 작성하지 않는다.

---

## T00. 대상·환경 (먼저 읽기)

| 항목 | 값 |
|---|---|
| 측정 대상 | `AuctionConfirmProcessor.closeEndedAuction(id)`를 **마감 대상 전량에 대해 순차로 도는 1회 드레인** |
| 측정 도구 | `org.springframework.util.StopWatch` (전체 드레인 ms) |
| DB | Testcontainers MySQL 8.4 — `@ActiveProfiles("test")` (기존 `application-test.yaml`의 `jdbc:tc:mysql:8.4:///...`) |
| 테스트 기반 | `@SpringBootTest @ActiveProfiles("test")` — 기존 `AuctionBidIntegrationTest`/`WalletConcurrencyTest`와 동일 |
| N 구간 | **100 / 1,000 / 10,000** |
| 절차 | N마다 **워밍업 1회(버림) + 본 측정 3회 → 중앙값** |
| 출력 | 프로젝트 루트 `result/` 아래 `test1.md`, `test2.md` … **실행마다 번호 증가**(덮어쓰지 않음) |

### 관련 코드 (as-built)
- 순차 루프 원본: `auction/application/AuctionCloseScheduler.closeEndedAuctions()` — `findOpenEndedBefore(now)` → for 루프 → `closeEndedAuction(id)` (건당 `REQUIRES_NEW` + 실패 try/catch).
- 건당 처리: `auction/application/AuctionConfirmProcessor.closeEndedAuction(id)` (`@Transactional(REQUIRES_NEW)`).
- 마감 대상 조회: `AuctionService.findOpenEndedBefore(now)` → `WHERE status='OPEN' AND end_at<=now` (인덱스 `idx_auction_status_end_at`).

---

## T01. 측정 대상은 스케줄러 메서드를 직접 호출하지 말 것 ⚠️

`AuctionCloseScheduler.closeEndedAuctions()` 에는 `@SchedulerLock(lockAtLeastFor="PT5S")` 가 걸려 있다.
이 메서드를 **반복 호출하면 직전 호출의 락이 최소 5초간 유지**돼, 다음 호출이 **SKIP되어 0ms로 측정**되는 함정이 있다.

**→ 하네스는 스케줄러 메서드를 호출하지 말고, 드레인 로직을 직접 재현해서 측정한다:**

```text
measureOnce():
    now = LocalDateTime.now()
    ids = auctionService.findOpenEndedBefore(now)
    StopWatch sw; sw.start()
    for (id : ids) {
        try { auctionService.closeEndedAuction(id); }   // 건당 REQUIRES_NEW (운영과 동일)
        catch (RuntimeException e) { /* 실패 격리: 로그만, 계속 */ }
    }
    sw.stop()
    return sw.getTotalTimeMillis()
```

- 이 루프는 스케줄러 원본 루프와 **동일한 호출**(`findOpenEndedBefore` + `closeEndedAuction`)이라 측정이 운영과 충실하다.
- **STEP 3 스왑 포인트**: 이 `for` 루프만 `ThreadPoolTaskExecutor` 병렬 제출로 바꾸면 병렬 측정이 된다. 하네스 나머지(시드·계측·출력)는 그대로 재사용. → `measureOnce(closeStrategy)` 처럼 **드레인 전략만 주입 가능하게** 설계 권장.

### 추가 함정 — 주기 스케줄러 자동 실행 차단
`@Scheduled(fixedDelayString="PT1M")` 가 테스트 컨텍스트에서 자동 발화하면, 백그라운드 스케줄러가 측정 중인 경매를 닫아 결과를 오염시킨다.
- 벤치마크 컨텍스트에서 **주기 스케줄링이 발화하지 않도록** 처리할 것. (예: 벤치마크용 `@TestConfiguration`에서 스케줄링 비활성, 또는 `spring.task.scheduling` 차단/프로퍼티 가드 등 — Codex가 현재 `@EnableScheduling` 위치 확인 후 안전한 방법 선택)
- 최소한 측정 직전 `findOpenEndedBefore` 로 대상이 시드한 N과 일치하는지 sanity check.

---

## T02. 시드 — closeEndedAuction "무거운 경로"가 실제로 돌게 (핵심)

마감 1건이 trade·chat_room·system message 생성까지 타려면 **낙찰자 있는 경매**여야 한다.
`closeEndedAuction`은 내부적으로 `findByIdForUpdate` → `attachWinningBid(bidMapper.findWinningByAuctionForUpdate(id))` 로 **`status='WINNING'` 입찰을 조회해 낙찰자(buyer)를 얻는다**(`AuctionRepositoryImpl:68`).
**→ 각 경매마다 `status='WINNING'` 입찰 1건이 반드시 있어야 한다.** 없으면 유찰(FAILED) 경로로 빠져 trade가 안 생긴다.

### 멤버 (1회만 생성, 전 경매 공유)
- **seller 1명, buyer 1명**으로 충분 (멤버는 여러 post/trade에 재사용 가능).
- 생성은 기존 패턴대로 `memberService.create(email, encodedPassword, nickname)` (자동으로 wallet도 생성됨 — 무관하지만 정상).

### 경매 1건당 시드 (FK 순서 주의 — 순환 참조)
`auction.winning_bid_id → bid` FK 이고 `bid.auction_id → auction` FK 라 순서가 꼬인다. 운영 흐름과 같은 순서로:

```text
1) INSERT post     (member_id=seller, trade_type='AUCTION', status='OPEN', title/content/category/location 등 NOT NULL 채움)
2) INSERT auction  (post_id, start_price, current_price=bidPrice, bid_unit=100,
                    end_at = 과거(now - 1분), status='OPEN', winning_bid_id=NULL, bid_count=1)
3) INSERT bid      (auction_id, member_id=buyer, bid_price=bidPrice, status='WINNING')  → bid_id 획득
4) UPDATE auction SET winning_bid_id = bid_id WHERE auction_id = ?   ← 낙찰 입찰 연결
```

- **성능**: N=10,000이면 건별 단건 INSERT는 느리다 → **JDBC batch insert**(`jdbcTemplate.batchUpdate`)로 시드. post/auction/bid 각 단계를 batch로.
- `post`의 NOT NULL 컬럼은 V1 스키마 기준으로 모두 채울 것(빈 값이면 INSERT 실패).
- bid_price 는 고정값(예: 1,100)으로 충분. 경로만 타면 되고 금액 검증은 마감에서 안 함.
- **payment/wallet 시드 불필요**: `closeEndedAuction`은 정산을 하지 않는다(정산은 거래 완료 시점). close 경로는 trade/chat/system message만 생성.

### 시드 정확성 sanity check (필수)
본 측정 전에 **N=2 정도로 1회 닫아보고**, `SELECT COUNT(*) FROM trade WHERE ...` 가 2건인지 확인하는 검증을 하네스에 넣을 것.
→ 0건이면 무거운 경로를 안 탄 것(시드 잘못) → 측정이 무의미. (이 sanity check는 측정값에서 제외)

---

## T03. 멱등 함정 — 매 측정 전 재시드 ⚠️

마감은 멱등(`WHERE status='OPEN'` + 닫으면 OPEN 아님). 한 번 드레인하면 **그 경매들이 다 닫혀** 다음 측정 때 대상이 0건이 된다.

```text
for N in [100, 1000, 10000]:
    # 워밍업 1회 (측정값 버림)
    cleanReseed(N); measureOnce()

    # 본 측정 3회
    times = []
    repeat 3:
        cleanReseed(N)            # ← 매번 새로 시드 (필수)
        times.add( measureOnce() )

    median = sort(times)[1]       # 3개 중 가운데
    record(N, times, median)
```

- `cleanReseed(N)`: 이전 시드 잔여를 정리(또는 매번 새 post/auction/bid 생성)하고 OPEN·과거 end_at 경매 N건을 만든다.
- 트랜잭션 롤백으로 정리가 어려우면(닫기가 커밋되므로) **명시적 DELETE 또는 매 회 새 키로 생성** 중 안정적인 방법 선택. 측정 간 **독립성**만 보장되면 됨.

---

## T04. 출력 — result/testN.md (번호 자동 증가)

- 위치: **프로젝트 루트 `result/`** (이미 존재). 없으면 생성.
- 파일명: 기존 `result/test*.md` 중 최대 번호 +1 → `test{n}.md`. **기존 파일 덮어쓰기 금지.**
- 포맷(예시):

```markdown
# 경매 마감 벤치마크 — test3

## 측정 환경
- 모드: 순차 (sequential baseline)
- 앱 논리 코어: 8            (Runtime.getRuntime().availableProcessors())
- DB: Testcontainers MySQL 8.4 (앱과 동일 호스트 / 컨테이너)
- HikariCP maximum-pool-size: 10 (기본값, 공유 풀)
- 측정 시각: 2026-06-23T14:20:00

## 결과 (단위: ms, 워밍업 제외 3회 → 중앙값)
| N      | run1 | run2 | run3 | median |
|--------|------|------|------|--------|
| 100    | 121  | 118  | 120  | 120    |
| 1000   | 1185 | 1190 | 1180 | 1185   |
| 10000  | 11920| 11880| 11950| 11920  |

## 메모
- (자동/수동 관찰 메모: 선형성 등)
```

- 환경 메타는 **하드코딩 금지** — 코어 수는 `availableProcessors()`, 풀 크기는 `HikariDataSource.getMaximumPoolSize()` 등 런타임 값으로 채울 것.
- 표는 Claude가 그래프로 분석하므로 **md 표면 충분**(CSV 불필요).

---

## T05. 실행 방식 — 평소 빌드에서 자동 실행 금지

- N=10,000은 무겁다 → `./gradlew test`마다 돌면 안 됨.
- `@Tag("benchmark")` 또는 `@Disabled("manual benchmark — run explicitly")` 로 막고, **명시적으로만** 실행(`./gradlew test --tests "*AuctionCloseBenchmark*"` 또는 태그 필터).

---

## T06. 클래스/파일 배치 (제안)

```
src/test/java/com/ssafy/nanum/auction/benchmark/
  AuctionCloseBenchmark.java     ← @SpringBootTest @ActiveProfiles("test"), @Tag("benchmark")
                                    measureOnce(strategy) / cleanReseed(N) / writeResult()
  (선택) BenchmarkSeeder.java     ← JDBC batch 시드 헬퍼
  (선택) BenchmarkResultWriter.java ← result/testN.md 번호링·기록
```

- 측정 대상 호출은 `auctionService.findOpenEndedBefore` + `auctionService.closeEndedAuction` 주입받아 사용(스케줄러 빈 직접 호출 금지 — T01).
- **STEP 3 확장 지점 주석**: `measureOnce`의 드레인 루프에 "여기를 병렬로 교체" 표시.

---

## DoD (이 스펙의 완료 기준)

```
[ ] 시드가 status='WINNING' 입찰을 만들어 closeEndedAuction의 trade 생성 경로가 실제로 돈다 (sanity: trade COUNT 일치)
[ ] 스케줄러 @SchedulerLock 메서드를 직접 반복 호출하지 않는다 (드레인 로직 재현으로 측정)
[ ] 주기 @Scheduled 가 측정 중 자동 발화하지 않는다
[ ] N=100/1000/10000 각각 워밍업1 + 본측정3 → 중앙값 기록
[ ] 매 측정 전 재시드로 멱등 함정 회피
[ ] result/test{n}.md 로 번호 증가 저장(덮어쓰기 없음), 환경 메타는 런타임 값
[ ] @Tag/@Disabled 로 일반 빌드에서 제외
[ ] measureOnce 의 드레인 루프가 STEP 3 병렬 전략으로 교체 가능하게 분리됨
```

---

## 다음 단계 (이 스펙 이후)
- **STEP 3**: `measureOnce`에 병렬 드레인 전략(`ThreadPoolTaskExecutor`, 스레드 수 파라미터) 추가 → 같은 하네스로 재측정 → `result/test{n}.md` 모드만 "parallel(threads=N)"로.
- **STEP 4**: 스레드 수 스윕(무릎 탐색) + HikariCP `pending` 관찰.
- 측정값(testN.md)을 Claude에 전달 → 그래프·분석.
