# Sprint Spec — 경매 마감 병렬화 (STEP 3: 운영 구현 + 벤치마크 연결)

> **목적**: 순차 마감 드레인을 **`ThreadPoolTaskExecutor` 기반 병렬**로 바꾼다.
> 운영 코드(스케줄러)와 벤치마크가 **같은 드레인 로직**을 쓰게 추출하고, 벤치마크는 **스레드 수를 인자로** 받아 STEP 4 스윕에 바로 연결되게 한다.
>
> **이 스펙은 Codex 구현용.** 기획자(Claude)는 코드를 작성하지 않는다.
> **"스레드 수를 바꿔가며"는 STEP 4(벤치마크)에서만. 운영은 설정값 1개로 고정.**

---

## T00. 배경 — 현재 구조 & 측정 정합성

- 현재 순차 루프: `AuctionCloseScheduler.closeEndedAuctions()` → `findOpenEndedBefore(now)` → for 루프 → `auctionService.closeEndedAuction(id)` (건당 `@Transactional(REQUIRES_NEW)`).
- STEP 1 벤치마크는 **조회(`findOpenEndedBefore`)를 타이머 밖**에 두고 **드레인 루프만** StopWatch로 측정했다. ([AuctionCloseBenchmark.measureOnceSequential] line 112~128)
- ⚠️ **STEP 3 병렬도 드레인만 측정**해야 before/after가 공정 → 드레인을 별도 메서드로 추출하고, 벤치마크는 그걸 호출해 측정.

### 측정값(참고, test2)
- 순차 건당 ~33ms, 선형. N=2,000 = 65.8s로 이미 55s 윈도우 초과. 병렬화로 이 시간을 줄이는 게 목표.

---

## T01. 드레인 로직 추출 — 스케줄러·벤치마크 공유 (핵심)

새 컴포넌트 `AuctionCloseRunner` 를 만들고, **드레인을 스레드 수 인자로 받게** 한다. 운영·벤치마크가 이 한 메서드를 공유한다.

```text
@Component
class AuctionCloseRunner {
    AuctionService auctionService;   // findOpenEndedBefore, closeEndedAuction
    AuctionCloseProperties props;    // threads 설정값 (T04)

    // 운영용: 스케줄러가 호출 (스캔 포함)
    void closeEndedAuctions() {
        List<Long> ids = auctionService.findOpenEndedBefore(LocalDateTime.now());
        drain(ids, props.getThreads());
    }

    // 공유 드레인: ids 와 스레드 수를 받아 처리. 벤치마크는 이걸 직접 호출(스캔은 밖에서).
    void drain(List<Long> auctionIds, int threads) {
        if (threads <= 1) {
            for (Long id : auctionIds) closeOne(id);          // 순차 = STEP 1 baseline 재현
            return;
        }
        ThreadPoolTaskExecutor executor = newExecutor(threads);   // 전용 풀 (T02)
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (Long id : auctionIds) {
                futures.add(executor.submit(() -> closeOne(id)));  // 작업 단위 = auction 1건
            }
            for (Future<?> f : futures) f.get();                   // 전부 완료 대기
        } finally {
            executor.shutdown();
        }
    }

    // 건당 독립 트랜잭션 + 실패 격리 (기존 장점 유지)
    void closeOne(Long auctionId) {
        try {
            auctionService.closeEndedAuction(auctionId);   // @Transactional(REQUIRES_NEW) — 워커 스레드별 독립 트랜잭션/커넥션
        } catch (RuntimeException e) {
            log.warn("close failed. auctionId={}", auctionId, e);   // 1건 실패가 나머지 안 막음
        }
    }
}
```

**왜 이 구조인가**
- `drain(ids, threads)` 하나로 **순차(threads=1)·병렬(threads>1)** 둘 다 커버 → STEP 4 스윕이 `drain(ids, 1/2/4/8/16)` 으로 끝.
- `closeEndedAuction` 은 이미 `REQUIRES_NEW` 라, **워커 스레드마다 새 트랜잭션·새 커넥션**을 잡는다(스레드 바운드). 풀(10)보다 스레드가 많으면 커넥션 대기 → STEP 4의 천장 측정 대상.
- `drain` 자체에는 `@Transactional` 을 걸지 않는다(디스패치만).

---

## T02. 전용 ThreadPoolTaskExecutor — 큐 함정 방지

`newExecutor(int threads)`:
```text
ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
ex.setCorePoolSize(threads);
ex.setMaxPoolSize(threads);              // core=max 고정
ex.setQueueCapacity(대상 수 이상 또는 충분히 큰 유한값);  // ⚠️ 기본 무한 큐면 사실상 1스레드 — 반드시 유한 명시
ex.setThreadNamePrefix("auction-close-");
ex.setWaitForTasksToCompleteOnShutdown(true);
ex.initialize();
```
- ⚠️ **`corePoolSize`·`queueCapacity` 명시 필수.** 기본값(core 1 / 무한 큐)이면 병렬화한 줄 알았는데 1스레드로 돈다.
- 전역/Tomcat 풀과 **별개**(여기서 새로 생성). 1분 주기 스케줄러라 매 호출 생성·종료 비용은 무시 가능. (관리 빈으로 빼도 무방하나, 벤치마크에서 스레드 수를 바꿔야 하므로 **인자 기반 생성**이 단순)

---

## T03. 스케줄러 배선 — @SchedulerLock 유지, 안쪽만 병렬

```text
@Scheduled(fixedDelayString="PT1M")
@SchedulerLock(name="auctionCloseScheduler.closeEndedAuctions", lockAtMostFor="PT55S", lockAtLeastFor="PT5S")
void closeEndedAuctions() {
    runner.closeEndedAuctions();    // 위임. 락은 그대로 (한 노드만 실행), 안쪽이 병렬
}
```
- ShedLock·`@Scheduled` 주기 그대로. **병렬화는 "한 노드가 도는 그 잡 안에서" 일어난다**(여전히 단일 노드 실행).
- 기존 스케줄러의 성공/실패 카운트 로그는 유지하거나 runner로 옮김.

---

## T04. 스레드 수 외부 설정 — 운영은 값 1개

```yaml
# application.yaml
auction:
  close:
    threads: ${AUCTION_CLOSE_THREADS:6}   # [설계 결정 필요] 기본값 — STEP 4 스윕 무릎 측정 후 확정. 잠정 6
```
```text
@ConfigurationProperties("auction.close")
class AuctionCloseProperties { int threads = 6; ... }
```
- 운영은 이 **설정값 하나**로 고정. env 오버라이드 가능 → 환경(AWS 등)별 재튜닝.
- ⚠️ **공유 커넥션 풀(10)에서 API 헤드룸을 남기는 캡** — 기본값은 풀보다 작게(예: 6). 무릎 측정 후 `min(무릎, 풀−API보장분)` 으로 확정.

---

## T05. 벤치마크 연결 — 드레인만 측정, threads 인자화

`AuctionCloseBenchmark` 수정(STEP 1 파일 재사용):
- 측정 메서드를 `measureOnce(int size, int threads)` 형태로 일반화:
```text
measureOnce(size, threads):
    ids = auctionService.findOpenEndedBefore(now)   // ← 타이머 밖 (STEP 1과 동일)
    assert ids.size() == size
    StopWatch sw; sw.start()
    runner.drain(ids, threads)                       // ← 운영 코드 그대로 측정
    sw.stop()
    return sw.getTotalTimeMillis()
```
- 기존 `sequentialBaseline()` 은 `measureOnce(size, 1)` 로 재현(동일 결과여야 함 — 회귀 확인).
- 시드 헬퍼·재시드·result 출력은 그대로. **모드 표기**만 `parallel(threads=N)` 추가.
- STEP 4(스윕)가 이 `measureOnce(size, threads)` 를 threads 배열로 돌린다.

### T05-b. 시드 다양화 (벤치마크 충실도)
- 현재 시드는 seller 1·buyer 1 공유. 병렬에서 모든 trade INSERT가 **같은 member 행을 FK 참조**한다.
- FK 참조는 **공유(S) 락**이라 INSERT끼리는 서로 안 막지만(호환), **운영(판매자 제각각)과 동형**으로 만들고 잠재적 상호작용을 배제하려면 **seller/buyer를 M명(예: 50) 풀로 round-robin** 시드 권장.
- 우선순위: 정합성 아님(측정 충실도). 단일 seller로도 동작은 하나, **병렬 측정엔 다양화 적용**.

---

## T06. 정합성 — 병렬화해도 안 깨지는지 (별도 검증 테스트)

> 벤치마크와 별개로, 병렬 드레인의 **정확성 단언** 테스트 1개. (측정 아님)

- 소량(예: 50건) 시드 → `runner.drain(ids, 8)` → 단언:
  - 전건 마감 완료 (잔여 OPEN 0)
  - `trade` 정확히 50건 (중복 생성 없음)
  - 각 auction `winning_bid` 의 bid status 전이 정상(WON), `WINNING` 잔존 0
  - chat_room 50건
- 이 테스트는 일반 테스트로 둬도 되고(@Tag 없이), 소량이라 빠름.

---

## DoD

```
[ ] AuctionCloseRunner.drain(ids, threads) 추출 — threads<=1 순차 / >1 병렬, 둘 다 동작
[ ] 전용 ThreadPoolTaskExecutor: corePoolSize=maxPoolSize=threads, queueCapacity 유한 명시, namePrefix
[ ] 건당 closeEndedAuction(REQUIRES_NEW) + 작업별 try/catch(실패 격리) 유지
[ ] 스케줄러는 runner 위임 + @Scheduled/@SchedulerLock 그대로 (단일 노드·1분)
[ ] auction.close.threads 외부 설정(@ConfigurationProperties), 기본값 보수적(잠정 6)
[ ] 벤치마크 measureOnce(size, threads): 조회는 타이머 밖, drain만 측정 (STEP 1과 정합)
[ ] sequentialBaseline = measureOnce(size,1) 로 재현되어 기존 순차 수치와 일치(회귀)
[ ] 시드 seller/buyer 다양화(병렬 측정 충실도)
[ ] 병렬 정합성 테스트(소량): 전건 마감 / trade 무중복 / WINNING 단일
```

## [설계 결정 필요]
- `auction.close.threads` **운영 기본값** → STEP 4 무릎 측정 후 확정(잠정 6).
- `queueCapacity` 값/거부 정책(전량 큐잉 vs 상한).

## 다음 단계
- **STEP 4**: `measureOnce(size, threads)` 를 `threads = [1, 2, 4, 6, 8, 12, 16]` 로 스윕(1=순차 기준선 포함) → 무릎·천장·상한.
