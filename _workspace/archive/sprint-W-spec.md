# Sprint W-A 구현 스펙 — 충전형 지갑(예치금) 전환 (결제→포인트, 기계적)

> 작성: 2026-06-18 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 백엔드 `Sprint W-A` (docs/구현_체크리스트.md, docs_taesun/구현_체크리스트_최태선.md §W-A)
> 설계 근거: `study/wallet-auction-concurrency-spec.md`, `docs/ERD_수정본.md`, `docs/code-graph.md`
> ✅ 팀 합의: PG는 **충전 1회에만**, 입찰·즉시구매는 **내부 포인트 이동**.

---

## 0. 범위 — 반드시 지킬 것

### ✅ 이 스펙(W-A)에서 구현
결제 → 포인트의 **기계적 전환**. 단일 스레드 기준 기능 동작.

### ❌ 절대 손대지 말 것 (최태선이 W-B에서 직접)
- **오버드로 방지(원자 조건부 UPDATE)** — W-A의 `hold`/`deduct`는 **"SELECT로 잔액 확인 → UPDATE 차감"의 단순 버전**으로 둔다. `WHERE available >= amount` 같은 원자 조건 **넣지 말 것**.
- **데드락 방지(락 순서 정렬)** — 지갑 락 정렬 헬퍼 **만들지 말 것**. 그냥 필요한 순서대로 잠가도 됨.
- **멱등성(ref_key UNIQUE / 중복 처리)** — `point_ledger.ref_key`는 컬럼만 만들고 **UNIQUE 제약·중복검사 로직 넣지 말 것**.
- **Redis / 부하 최적화** — 일절 없음.

> 이유: 위 4개는 최태선이 "버그 재현 → 해결 → 측정"으로 직접 강화하며 포트폴리오 자료를 만든다. Codex가 미리 넣으면 안 된다.

### 공통 설계
- 인증: 전부 `@AuthMember Long memberId`. `/api/wallet/**`는 화이트리스트 아님(authenticated 기본).
- 금액: `Money` Shared Kernel 또는 `long`(원 단위). 기존 도메인과 통일.
- 트랜잭션: 쓰기 `@Transactional`, 조회 `@Transactional(readOnly=true)`.
- 에러 포맷 `{code, message, field?}`, `BusinessException` + `ErrorCode`.
- 도메인 종류: **wallet은 단순 도메인(계층형)** — 패키지 `controller / service / repository / domain / dto`.

---

## T01 — Flyway 스키마 (신규 V5, V6 — 기존 V1~V4 수정 금지)

`src/main/resources/db/migration/V5__add_wallet.sql`
```sql
CREATE TABLE wallet (
  member_id   BIGINT      NOT NULL PRIMARY KEY,
  available   BIGINT      NOT NULL DEFAULT 0,   -- 쓸 수 있는 잔액
  held        BIGINT      NOT NULL DEFAULT 0,   -- 입찰로 잠긴 금액
  version     BIGINT      NOT NULL DEFAULT 0,   -- (W-B 낙관적 락 대비, W-A에선 미사용)
  created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_wallet_member FOREIGN KEY (member_id) REFERENCES member(member_id),
  CONSTRAINT ck_wallet_nonneg CHECK (available >= 0 AND held >= 0)
);
```

`src/main/resources/db/migration/V6__add_point_ledger.sql`
```sql
CREATE TABLE point_ledger (
  ledger_id   BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id   BIGINT       NOT NULL,
  type        VARCHAR(20)  NOT NULL,            -- DEPOSIT/HOLD/RELEASE/SETTLE/BUYNOW
  amount      BIGINT       NOT NULL,
  ref_key     VARCHAR(100) NULL,                -- ⚠️ UNIQUE 제약은 W-B.3(멱등)에서. 여기선 그냥 컬럼
  ref_type    VARCHAR(20)  NULL,                -- BID/AUCTION/CHARGE 등
  ref_id      BIGINT       NULL,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ledger_member FOREIGN KEY (member_id) REFERENCES member(member_id),
  CONSTRAINT ck_ledger_type CHECK (type IN ('DEPOSIT','HOLD','RELEASE','SETTLE','BUYNOW'))
);
CREATE INDEX idx_ledger_member_created ON point_ledger (member_id, created_at);
```
- 회원가입 시 wallet 자동 생성할지(트리거/회원가입 훅) vs 최초 충전 시 생성(upsert)할지 결정 필요. **권장: 최초 접근 시 없으면 생성(`INSERT ... ON DUPLICATE KEY UPDATE` 또는 service에서 findOrCreate)**.

---

## T02 — Wallet 도메인 + Repository (단순 버전)

**도메인**: `wallet/domain/Wallet.java` (POJO, `@Getter @Builder @NoArgsConstructor @AllArgsConstructor`)
- 필드: `memberId, available, held, version`
- 편의 메서드: `total()` = available + held (검증/테스트용). 상태 직접 set은 Mapper resultMap 용 setter만.

**Mapper**: `wallet/repository/WalletMapper.java` + `WalletMapper.xml`
```
Wallet findByMemberId(Long memberId);
Wallet findByMemberIdForUpdate(Long memberId);   -- SELECT ... FOR UPDATE
int insertIfAbsent(Long memberId);                -- INSERT IGNORE / ON DUPLICATE (findOrCreate용)
int deposit(@Param("memberId") Long id, @Param("amount") long amount);   -- available += amount
int deduct(@Param("memberId") Long id, @Param("amount") long amount);    -- available -= amount, held += amount  (★단순: 조건 없음)
int restore(@Param("memberId") Long id, @Param("amount") long amount);   -- held -= amount, available += amount
```
> ⚠️ `deduct`에 `WHERE available >= amount` **넣지 말 것**(W-B.1). 잔액 검증은 T04 서비스에서 SELECT로 선확인.

XML 예 (deduct — 단순):
```xml
<update id="deduct">
  UPDATE wallet SET available = available - #{amount}, held = held + #{amount}
   WHERE member_id = #{memberId}
</update>
```

---

## T03 — PointLedger 기록 (단순)

**도메인**: `wallet/domain/PointLedger.java` POJO
**Mapper**: `wallet/repository/PointLedgerMapper.java` + xml
```
int insert(PointLedger ledger);                          -- ref_key 있으면 같이 저장(검사 X)
List<PointLedger> listByMember(@Param("memberId") Long id, @Param("offset") int o, @Param("size") int s);
long countByMember(Long memberId);
```
> ⚠️ `existsByRefKey` 등 멱등 검사 메서드 **만들지 말 것**(W-B.3).

---

## T04 — WalletService (계층형, 단순 버전)

`wallet/service/WalletService.java`
```
@Transactional
deposit(memberId, amount, refType, refId):
    insertIfAbsent(memberId)
    walletMapper.deposit(memberId, amount)
    ledger.insert(DEPOSIT, amount, ...)

@Transactional
hold(memberId, amount, refType, refId):
    insertIfAbsent(memberId)
    Wallet w = walletMapper.findByMemberIdForUpdate(memberId)   -- 행 락
    if (w.getAvailable() < amount) throw INSUFFICIENT_BALANCE   -- ★ SELECT 확인(단순)
    walletMapper.deduct(memberId, amount)
    ledger.insert(HOLD, amount, ...)

@Transactional
release(memberId, amount, refType, refId):
    walletMapper.findByMemberIdForUpdate(memberId)
    walletMapper.restore(memberId, amount)
    ledger.insert(RELEASE, amount, ...)

@Transactional(readOnly=true)
getBalance(memberId), listLedger(memberId, page, size)
```
> ⚠️ 락 정렬 헬퍼 없음. `hold`는 "FOR UPDATE → if 확인 → deduct"의 **TOCTOU 있는 단순 버전**(W-B.1에서 원자 UPDATE로 교체 예정).

---

## T05 — 충전 API

```
POST /api/wallet/charge   { amount, pgPaymentKey? }
→ WalletController.charge(@AuthMember memberId, ChargeRequest)
→ (PG 승인) PgClient.approve(amount)  -- 기존 payment 인프라 재사용. W-A는 MockPgClient 허용. 실제 Toss·정산은 전성환 조율
→ WalletService.deposit(memberId, amount, CHARGE, null)
→ 200 { balance }
```
- PG 실패 → `CHARGE_FAILED`. amount > 0 검증(`@Valid`).
- ⚠️ payment 도메인 경계: 충전 PG 연동의 실제 결합부는 **전성환과 조율**. W-A에선 `PgClient.approve` 호출 + deposit 까지만.

## T06 — 잔액 / 내역 조회 API
```
GET /api/wallet/me            → { available, held, total }
GET /api/wallet/me/ledger?page=&size=  → PageResponse<LedgerResponse>
```
- 응답 DTO에 내부 키 없음.

---

## T07 — 입찰 전환 (기존 §4.2 PG 경로 대체) ⚠️ AuctionService 수정

현재(code-graph 기준): 입찰이 **2단계** — `POST /bids`(PG 결제창 정보) → `POST /bids/confirm`(PgClient.approve + PaymentService.hold + placeBid).

**전환 후: 외부 PG가 없으므로 단일 단계로 통합.**
```
POST /api/auctions/{auctionId}/bids   { amount }
→ AuctionService.placeBid (단일 트랜잭션)
   auctionRepository.findByIdForUpdate(auctionId)     -- 경매 행 락(기존)
   auction.placeBid(...) 검증 (기존 도메인 규칙 R10~R12)
   WalletService.hold(bidderId, amount, BID, bidId)   -- ★ PaymentService.hold(PG) 대체
   직전 WINNING 입찰자 → WalletService.release(prevBidderId, prevAmount)  -- ★ PaymentService.refund 대체
   (Auction.placeBid: 기존 WINNING→OUTBID, 신규 WINNING, currentPrice/winningBidId 갱신)
→ 200
```
- **제거**: `POST /bids/confirm` 엔드포인트, `PgClient.approve` 호출, `PaymentService.hold/refund` 호출, payment row 생성.
- 잔액 부족 → `INSUFFICIENT_BALANCE` (WalletService에서). 입찰 미성립.
- ⚠️ 지갑 락 순서 정렬 **하지 말 것**(W-B.2). 일단 bidder→prevBidder 순서 그대로.
- `BidPlaced` / `BidOutbid` 도메인 이벤트는 유지(WebSocket 브로드캐스트). 단 `BidOutbid`의 "PG 환불" 후처리는 제거(이미 release로 동기 처리).

## T08 — 즉시구매 전환 (기존 §4.3 대체)
```
POST /api/auctions/{auctionId}/buy-now   (요청 바디 없음 또는 {})
→ AuctionService.buyNow (단일 트랜잭션)
   findByIdForUpdate → auction.buyNow() (기존 규칙 R13/R14, status RESERVED, 기존 Bid LOST)
   WalletService.hold(buyerId, buyNowPrice, BUYNOW, ...)    또는 즉시 결제 성격이면 deduct+SETTLE 의미로
   직전 WINNING 입찰자 1명 → WalletService.release(...)     -- 밀린 사람은 이미 release됨 → 직전 1명만
   TradeService.forAuction 생성 (기존)
   ChatRoomService 생성 (기존, 전성환)
→ 200
```
- **제거**: `POST /buy-now/confirm`, `PgClient.approve`, `PaymentService.hold`, PG 즉시결제 옵션.
- `BuyNowConfirmed` 이벤트 유지.

> T07/T08 공통: payment 도메인 코드(전성환) 자체는 **삭제하지 않는다**. 입찰/즉시구매 경로에서 **호출만 제거**하고 WalletService로 교체. (payment는 충전 PG 정도로 축소 — 전성환 조율)

---

## T09 — ErrorCode 추가
- [ ] `INSUFFICIENT_BALANCE` ("포인트 잔액이 부족합니다")
- [ ] `WALLET_NOT_FOUND`
- [ ] `CHARGE_FAILED`

---

## 검증 (Codex 완료 기준 — W-A 한정)
- [ ] `./gradlew build` 통과
- [ ] 충전 → 잔액 증가, 입찰 → available 감소/held 증가, 상위 입찰 시 직전자 available 복구 (단일 스레드 happy path)
- [ ] 입찰/즉시구매에서 PgClient·PaymentService.hold 호출 제거됨
- [ ] `/bids/confirm`, `/buy-now/confirm` 제거 후 프론트 계약 변경점 명시
- [ ] ⚠️ 동시성 테스트·원자 UPDATE·락 정렬·멱등·Redis는 **포함하지 않음** (W-B, 최태선)

> 리뷰는 별도 패스(`nanum-review`). W-A 머지 후 최태선이 W-B(오버드로→데드락→멱등→Redis)를 순서대로 강화.
