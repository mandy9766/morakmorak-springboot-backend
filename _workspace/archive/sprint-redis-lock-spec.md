# Sprint Spec — 경매 입찰 Redis 분산 락 (DB 커넥션 보호)

> 입력: Codex 구현용. 출력: 동시 입찰/즉시구매 시 Redis 분산 락으로 DB 진입 요청 수를 줄여,
> 입찰 부하가 조회 API(목록 등)로 전파되는 현상을 완화한다.
> 정합성(WINNING 단일성·최고가 단일성)은 기존 `SELECT … FOR UPDATE`가 계속 보증한다.
> **Redis 락은 DB 부하 차단용(best-effort)이고, DB row lock을 대체하지 않는다 — FOR UPDATE 제거 금지.**

생성: 2026-06-22 / 라이브러리 결정: **Redisson** / 실패 정책: **Fail-fast**

---

## 0. 배경 (as-built 확인 결과)

| 항목 | 현재 상태 |
|---|---|
| Redis 의존성 | `spring-boot-starter-data-redis` 있음. `application.yaml` `spring.data.redis.host/port` 설정됨 (`REDIS_HOST:localhost`, `REDIS_PORT:6379`). **분산 락 용도로는 미사용** |
| ShedLock | JDBC 기반 (`SchedulerConfig`), Redis 아님 — 건드리지 않음 |
| 입찰 진입점 | `POST /api/auctions/{auctionId}/bids` → `AuctionController.requestBid` → `AuctionService.placeBid` |
| placeBid 트랜잭션 | `@Transactional(propagation = NOT_SUPPORTED)` — **트랜잭션 안 엶**. DB tx는 내부 `AuctionConfirmProcessor.confirmBid`(`@Transactional` + `findByIdForUpdate`)에서 시작 → **락 끼워넣기 최적 지점** |
| buyNow 진입점 | `POST /api/auctions/{auctionId}/buy-now` → `AuctionService.buyNow` |
| buyNow 트랜잭션 | **`@Transactional`** — 이미 tx 안에서 `loadForUpdate` 수행. → **재구성 필요** (T4) |
| 락 키 대상 | 입찰·즉시구매 모두 동일 auction row를 잠금 → **하나의 키로 통합** |

---

## 핵심 설계 원칙 (반드시 지킬 것)

1. **락 획득은 DB 트랜잭션 시작 전.** 락 → (성공 시) DB tx 진입. 순서가 뒤집히면 개선 효과(=DB 커넥션 점유 회피)가 사라진다.
2. **AOP 어드바이스 순서**: 분산 락 어스펙트가 트랜잭션 어드바이저보다 **바깥**에서 실행되어야 한다. `@Order`를 트랜잭션보다 낮은 값으로 둔다.
3. **fail-fast**: 짧은 `waitTime`(기본 150ms) 안에 락 미획득 시 즉시 `AUCTION_BID_BUSY`(409) 반환. DB로 들어가지 않는다.
4. **FOR UPDATE 유지**: `confirmBid`/`confirmBuyNow`/`closeEndedAuction`의 `findByIdForUpdate`는 그대로 둔다. 정합성 최종 보증선.
5. **락은 finally에서 항상 해제**, 내가 획득한 락만 해제(`isHeldByCurrentThread`).

---

## 태스크

### T1. build.gradle — Redisson 의존성 추가
- 파일: `build.gradle`
- 추가: `implementation 'org.redisson:redisson-spring-boot-starter:3.35.0'`
  - 버전은 Spring Boot 4.0.x / Spring Data Redis 호환 라인으로 확정(빌드 검증). 충돌 시 redisson 단일 `org.redisson:redisson` 사용 검토.
- Redisson starter가 자동으로 `RedissonClient` 빈을 구성한다. 별도 `RedisConfig`는 `spring.data.redis.*` 설정을 그대로 흡수하므로 추가 설정 불필요(검증 필요).

### T2. 분산 락 추상화 — `global/lock/`
신규 패키지 `com.ssafy.nanum.global.lock`.

**T2-1. `@DistributedLock` 어노테이션**
- 파일: `global/lock/DistributedLock.java`
- 속성:
  - `String key()` — SpEL. 예: `"'auction:' + #auctionId"`
  - `long waitTime() default 150` (ms) — fail-fast
  - `long leaseTime() default 5000` (ms) — 워치독 대신 명시적 lease (작업 최대 시간보다 넉넉히). Redisson 워치독을 쓰려면 `leaseTime = -1`이지만, **명시적 leaseTime 권장**(스레드 누수 시 무한 점유 방지).
  - `TimeUnit timeUnit() default MILLISECONDS`
- `@Target(METHOD) @Retention(RUNTIME)`

**T2-2. `DistributedLockAspect`**
- 파일: `global/lock/DistributedLockAspect.java`
- `@Aspect @Component` + `@Order(Ordered.HIGHEST_PRECEDENCE)` (트랜잭션보다 바깥 보장)
- 의존: `RedissonClient`
- 동작:
  ```
  @Around("@annotation(distributedLock)")
  1. SpEL로 key 평가 (메서드 파라미터 바인딩: DefaultParameterNameDiscoverer + StandardEvaluationContext)
  2. RLock lock = redisson.getLock(key)
  3. boolean acquired = lock.tryLock(waitTime, leaseTime, timeUnit)
  4. if (!acquired) throw new BusinessException(ErrorCode.AUCTION_BID_BUSY)
  5. try { return joinPoint.proceed(); }
     finally { if (lock.isHeldByCurrentThread()) lock.unlock(); }
  ```
- SpEL 평가 헬퍼는 인라인 또는 별도 `private` 메서드. (참고 패턴: 표준 Spring `@Cacheable` SpEL 평가 방식)

### T3. ErrorCode 추가
- 파일: `global/error/ErrorCode.java`
- 추가: `AUCTION_BID_BUSY(HttpStatus.CONFLICT, "다른 사용자가 입찰을 처리 중입니다. 잠시 후 다시 시도해 주세요.", null)`
  - 409 Conflict. 위치는 경매 관련 코드(`BUY_NOW_NOT_ALLOWED` 부근).
- `GlobalExceptionHandler`가 `BusinessException`을 `{code, message, field?}`로 직렬화하는지 확인(기존 경로 그대로 → 추가 작업 없음 예상).

### T4. 입찰 경로에 락 적용 — `AuctionService.placeBid`
- 파일: `auction/application/AuctionService.java`
- `placeBid`에 어노테이션 부착(시그니처/내부 로직 변경 없음, `NOT_SUPPORTED` 유지):
  ```java
  @DistributedLock(key = "'auction:' + #auctionId")
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public BidConfirmResponse placeBid(Long auctionId, Long bidderId, Long bidPrice) { ... }
  ```
- 어스펙트가 바깥, 트랜잭션은 confirmBid에서 시작되므로 **락 → DB tx 순서 자동 성립**.

### T5. 즉시구매 경로 재구성 + 락 적용 — `AuctionService.buyNow`
현재 `buyNow`가 `@Transactional`이라 락 전에 DB tx가 열림. 다음과 같이 재구성:

- 파일: `auction/application/AuctionService.java` (`buyNow`)
  - `@Transactional` → **제거**, `@Transactional(propagation = NOT_SUPPORTED)`로 변경 + `@DistributedLock(key = "'auction:' + #auctionId")` 부착.
  - 현재 `buyNow`가 tx 안에서 하던 `loadForUpdate` + `sellerIdOf` + `auction.validateBuyNow(...)` 검증 로직을 **`AuctionConfirmProcessor.confirmBuyNow` 안으로 이동**(confirmBuyNow는 이미 `@Transactional`이고 `loadForUpdate`로 동일 auction을 잠금).
  - 재구성 후 `buyNow`는 사실상 `return confirmProcessor.confirmBuyNow(auctionId, buyerId);` 한 줄(placeBid와 동형).
- 파일: `auction/application/AuctionConfirmProcessor.java` (`confirmBuyNow`)
  - 메서드 진입부에서 `auction.validateBuyNow(buyerId, sellerId, LocalDateTime.now())` 호출 추가(현재는 `buyNow`에서만 검증 중). `sellerId`는 이미 `sellerIdOf(auction)`로 구함 → 그 직후 검증.
  - 검증 위치: `loadForUpdate` → `sellerIdOf` → `validateBuyNow` → `requireBuyNowPrice` → `auction.buyNow(...)` 순.
  - ⚠️ 기존 동작 보존: 검증 실패 시 던지던 에러코드/타이밍이 바뀌지 않는지 확인.
- `@Deprecated requestBuyNowPayment` 등 기존 deprecated 경로는 건드리지 않음(미사용).

### T6. 테스트
- 파일: `src/test/.../auction/` (기존 동시성 테스트 옆)
- **회귀(정합성) 테스트**: 동일 경매 N스레드 동시 입찰 → WINNING 단 1건, 최고가 단일성(기존 기준 그대로 통과해야 함).
- **락 동작 테스트**:
  - 락 보유 중 같은 auction 입찰 시도 → `AUCTION_BID_BUSY`(409) 반환 확인.
  - 다른 auction끼리는 서로 블로킹되지 않음(키 분리) 확인.
- **인프라**: Testcontainers MySQL + Redis 컨테이너 필요(`GenericContainer("redis:7-alpine")` 또는 Testcontainers Redis 모듈). H2 금지.
- 단순 단위로 검증 어려우면 어스펙트 동작은 `RedissonClient` mock + `tryLock` false 경로로 보강.

---

## DoD 체크 (완료 선언 전)
```
[ ] 락 획득이 DB 트랜잭션 시작보다 먼저 일어난다 (어스펙트 @Order < 트랜잭션)
[ ] placeBid / buyNow 둘 다 동일 키 'auction:{auctionId}'로 직렬화된다
[ ] 락 미획득 시 AUCTION_BID_BUSY(409), { code, message } 포맷
[ ] ErrorCode에 AUCTION_BID_BUSY 등록됨
[ ] confirmBid/confirmBuyNow/closeEndedAuction의 SELECT … FOR UPDATE 그대로 유지(정합성 보증선)
[ ] 락은 finally에서 isHeldByCurrentThread 확인 후 해제
[ ] buyNow validateBuyNow 검증이 confirmBuyNow(tx 내부)로 이동, 검증 누락/이중 없음
[ ] 동시 입찰 정합성 테스트 회귀 없음 (WINNING 1건 / 최고가 단일)
[ ] Redisson 버전 빌드 통과 (Spring Boot 4.0.x 호환)
[ ] application.yaml redis 설정으로 RedissonClient 자동 구성 동작 확인
```

## 주의 / 함정
- **락 키 통일**: 사용자 초안의 `auction:{id}:bid` 대신 `auction:{id}` — 즉시구매도 같은 row를 잠그므로 접미사로 분리하면 입찰↔즉시구매 경쟁이 직렬화되지 않는다.
- **leaseTime**: 입찰 트랜잭션 최대 소요시간보다 넉넉히(기본 5s). DB락 대기까지 포함해 너무 짧으면 작업 중 락 만료 위험. 다만 너무 길면 장애 시 회복 지연 → 5s 시작, 부하 테스트로 조정.
- **Redis 장애 시**: Redisson tryLock이 예외를 던지면 입찰 전체 실패가 됨. MVP는 그대로 두되, 운영 시 "Redis 다운 → 락 우회하고 DB락만으로 처리" 폴백은 별도 논의(현 스펙 범위 외).
- **map-underscore-to-camel-case 등 MyBatis 설정 무관** — 이 작업은 매퍼 변경 없음.

---

## 변경 후 code-graph 갱신 항목 (nanum-review 단계에서)
- `docs/code-graph.md` auction 앵커: placeBid/buyNow에 `@DistributedLock` 게이트 추가, 락 키 `auction:{id}`, 어스펙트 위치(`global/lock`) 기록.
- 인덱스 상단 "동시성 락" 줄에 Redis 분산 락(auction 입찰/즉시구매) 한 줄 추가.
