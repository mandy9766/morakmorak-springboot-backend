# Sprint Spec — 경매 마감 스레드 스윕 (STEP 4: 무릎 탐색 + API 헤드룸)

> **목적**: 병렬 마감의 **스레드 수를 바꿔가며** 처리량을 측정해, 처리량 곡선의 **무릎(knee)** 과 **공유 커넥션 풀 천장**을 숫자로 찾는다.
> 그 결과로 **운영용 마감 동시성 상한**(= min(무릎, 공유 풀 − API 보장분))을 데이터로 결정한다.
>
> **이 스펙은 Codex 구현용.** 기획자(Claude)는 코드를 작성하지 않는다.
> **"바꿔가며 스윕"은 벤치마크에만 있다. 운영 코드(Runner)는 스레드 수를 인자로 받기만 한다(STEP 3).**

---

## T00. 전제 (먼저 확인)

| 항목 | 의존 |
|---|---|
| STEP 1 하네스 | `AuctionCloseBenchmark` — 시드/재시드/`result/testN.md` 출력 |
| STEP 3 병렬 Runner | `AuctionCloseRunner.drain(List<Long> ids, int threads)` — ids와 스레드 수를 받아 드레인(threads=1 순차, >1 병렬) |
| STEP 3 측정 메서드 | `measureOnce(int size, int threads)` — 조회는 타이머 밖, `drain`만 StopWatch 측정 |
| STEP 3 시드 | seller/buyer 다양화(M명 round-robin) 적용본 |
| DB | Testcontainers MySQL 8.4, `@ActiveProfiles("test")` |
| 공유 풀 | HikariCP `maximum-pool-size` = 10 (기본, **API와 공유**) |

- 이 스펙은 **측정 전용**(테스트 코드). 운영 코드 변경 없음.
- 운영은 스레드 수 1개(설정값)로 고정. 여기서만 여러 값으로 호출.

---

## T01. 스윕 절차

```text
N = 10_000 (고정)
threadCounts = [1, 2, 4, 6, 8, 12, 16]   # 1 = 순차 기준선 포함, 공유 풀 10을 가로지르게

for t in threadCounts:
    # 워밍업 1회 (버림)
    cleanReseed(N); measureOnce(N, t)

    # 본 측정 3회
    times = []
    peakPending = []
    repeat 3:
        cleanReseed(N)                   # 멱등 함정 — 매번 재시드 (STEP 1과 동일)
        ids = findOpenEndedBefore(now)   # ← 조회는 타이머 밖
        sampler = startPendingSampler()  # 측정 중 HikariCP pending 샘플링 (T02)
        StopWatch sw; sw.start()
        runner.drain(ids, t)             # ← 스레드 수만 바꿔 재호출 (재시작 없음). drain만 측정
        sw.stop()
        peakPending.add( sampler.stopAndGetPeak() )
        times.add( sw.getTotalTimeMillis() )

    record(t, median(times), max(peakPending))
```

- **threads=1 포함**: STEP 1 순차 baseline(~33ms/건)을 같은 실행 안에 기준선으로 둬서 N배 비교가 바로 나옴.
- 측정 대상은 `drain(ids, t)` 만 (조회 제외) — STEP 1·STEP 3과 동일 정합.
- `cleanReseed(N)`: STEP 3의 **seller/buyer 다양화 시드** 사용. (드레인 전략은 STEP 3 `drain`이 threads 인자로 내부 분기)
- drain 내부에서 executor를 생성·`shutdown()` 하므로 스윕에서 누수 없음.

---

## T02. HikariCP `pending` 관찰 (커넥션 부족 신호)

병렬 드레인은 **짧게** 끝나므로, `runOnce` **실행 중에** 샘플링해야 한다(끝난 뒤엔 0).

- 접근: 공유 `DataSource`를 `HikariDataSource` 로 캐스팅 → `getHikariPoolMXBean()`:
  - `getThreadsAwaitingConnection()` → **pending** (커넥션 못 잡고 대기 중인 스레드 수)
  - (참고) `getActiveConnections()`, `getIdleConnections()`, `getTotalConnections()`
- 샘플러: 별도 스레드/`ScheduledExecutorService`로 `runOnce` 동안 **50~100ms 간격** 샘플 → **peak(최댓값)** 기록.
- 해석:
  - 스레드 수 ≤ 풀(10)이면 pending ≈ 0
  - 스레드 수 > 풀(10)이면(12, 16) pending이 **양수로 치솟음** → "초과분은 커넥션 기다리며 논다" = **공유 풀이 천장**이라는 증거

> Actuator/Micrometer가 테스트에 없으면 MXBean 직접 사용. (Micrometer 게이지 `hikaricp.connections.pending` 도 같은 값이지만 셋업 부담 큼 → MXBean 권장)

---

## T03. 출력 — result/test{n}.md (STEP 1과 동일 번호링)

```markdown
# 경매 마감 벤치마크 — test{n} (스레드 스윕)

## 측정 환경
- 모드: 병렬 스윕 (parallel sweep)
- N: 10,000 (고정)
- 앱 논리 코어: 8                 (Runtime.getRuntime().availableProcessors())
- DB: Testcontainers MySQL 8.4
- HikariCP maximum-pool-size: 10 (공유 풀)
- 측정 시각: ...

## 결과 (단위: ms, 워밍업 제외 3회 → 중앙값)
| threads | run1 | run2 | run3 | median(ms) | peak pending |
|---------|------|------|------|-----------|--------------|
| 2       | ...  | ...  | ...  | ...       | 0            |
| 4       | ...  | ...  | ...  | ...       | 0            |
| 6       | ...  | ...  | ...  | ...       | 0            |
| 8       | ...  | ...  | ...  | ...       | 0~?          |
| 12      | ...  | ...  | ...  | ...       | >0 (대기 발생)|
| 16      | ...  | ...  | ...  | ...       | >0 (천장)    |

## (참고) 순차 baseline
- STEP 1 test{k}.md 의 N=10,000 순차값: ___ ms

## 메모
- 무릎/상한 결정은 분석 단계(아래 T04)에서. 여기선 숫자만 기록.
```

- 환경 메타는 런타임 값(`availableProcessors()`, `getMaximumPoolSize()`).
- 표는 Claude가 그래프(②)·무릎 분석에 사용 → **md 표면 충분**.

---

## T04. 무릎·상한 결정 (분석 — 하네스가 자동 계산 X)

> 이 단계는 **측정값 해석**이라 코드로 자동 판정하지 않는다. result md의 숫자를 보고(또는 Claude에 전달) 결정한다.

1. **무릎(knee)**: median(ms)이 **가파르게 줄다 완만해지는** 스레드 수. (예: 6 이후 평평)
2. **천장 확인**: 무릎 이후 `peak pending`이 치솟으면 → 공유 풀(10)이 천장임을 확인.
3. **운영 동시성 상한** = **min( 무릎, 공유 풀 10 − API 보장분 )**
   - 무릎이 낮으면(예: 6, 10−4=6 이하) → 그대로 채택, 커넥션 4를 API에 보장.
   - 무릎이 높으면(예: 9) → API 헤드룸 위해 **일부러 낮춤**(성능 일부 양보).
4. **윈도우 검증**: 채택 상한 스레드의 median(ms)이 **< 55,000ms** 인지 확인 → 속도 양보가 마감 시한(`lockAtMostFor=55s`) 위반이 아님을 보장. 위반이면 상한을 올리거나 풀 확장 검토.
5. 결정된 상한값을 **STEP 3 운영 설정 기본값**(`auction.close.threads`)으로 반영.

---

## T05. 실행 방식

- N=10,000 × 6구간 × (워밍업1+본3) = 무겁다 → `@Tag("benchmark")`/`@Disabled` 로 일반 빌드 제외, 명시적 실행만.

---

## DoD

```
[ ] threads = [1,2,4,6,8,12,16] 각각 워밍업1 + 본측정3 → 중앙값 기록 (1=순차 기준선)
[ ] 매 측정 전 재시드(멱등 함정) + 시드는 seller/buyer 다양화(STEP 3 시드)
[ ] runner.drain(ids, threads) 를 재시작 없이 스레드만 바꿔 호출, 조회는 타이머 밖(drain만 측정)
[ ] drain 실행 중 HikariCP threadsAwaitingConnection(pending) peak 샘플링·기록
[ ] result/test{n}.md 번호 증가 저장, 환경 메타는 런타임 값, peak pending 컬럼 포함
[ ] (분석) 무릎·상한·윈도우 검증은 측정값 기반으로 결정 — 자동 판정 아님
[ ] @Tag/@Disabled 로 일반 빌드 제외
```

---

## 산출물 → Claude 전달
- `result/test{n}.md`(스윕) + STEP 1 순차 baseline test{k}.md → Claude가 **그래프 ②(무릎)** + 무릎/상한/윈도우 판정 + 면접용 해석 작성.
