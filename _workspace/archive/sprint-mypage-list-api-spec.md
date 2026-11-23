# 마이페이지 목록 API 백엔드 스펙 — MyPosts / MyBids / MyTrades / MyPayments

> 작성: 2026-06-12 (기획/PM 패스 — 구현 전 스펙)
> 대상 프론트: `MyPostsView`, `MyBidsView`, `MyTradesView`, `MyPaymentsView`
> 관련 체크리스트: `docs_taesun/구현_체크리스트_최태선_프론트엔드.md` FE-7 §81, `docs/구현_체크리스트_프론트엔드.md`
> 근거: `docs/code-graph.md` (as-built), `docs/ERD_수정본.md`

---

## 0. 결론 — 백엔드 API 부족이 맞다

네 화면 모두 **현재 백엔드에 전용 조회 API가 없다.** code-graph + Mapper 인터페이스로 교차 확인한 결과:

| 화면 | 필요한 데이터 | 현재 백엔드 상태 | 결론 |
|---|---|---|---|
| `MyPostsView` | 내가 등록한 게시글 목록 | `GET /api/posts`는 있으나 **작성자(member_id) 필터 없음** (`PostSearchCondition`에 ownerId 없음). `PostMapper`에 `listByMember` 없음 | **신규 필요** |
| `MyBidsView` | 내가 입찰한 경매 목록 | `BidMapper`는 `listByAuction`(단일 경매)만 존재. **`listByMember` 없음** | **신규 필요** |
| `MyTradesView` | 내 거래 목록(판매/구매·나눔) | code-graph trade §347 명시: "거래 목록/내 거래 조회 API가 아직 없음". `TradeMapper`는 단건 조회/수정만 | **신규 필요** |
| `MyPaymentsView` | 내 결제·정산 내역 | `PaymentMapper`는 bid/trade 기준 단건 조회만. **목록(payer 기준) 없음** | **신규 필요** |

> 프론트는 code-graph member §150 기준 이미 "준비중 메뉴"로만 렌더링 중 — 즉 화면 골격은 있고 백엔드 API만 빠져 있다.

---

## 1. 공통 설계 결정

- **엔드포인트 네임스페이스**: `GET /api/members/me/**` — 기존 `GET /api/members/me/favorites`(`FavoriteController`) 패턴을 그대로 따른다.
- **인증**: 전부 `@AuthMember Long memberId`. `/api/members/me/**`는 SecurityConfig 화이트리스트가 아니므로 authenticated 기본 적용 → 추가 인가 설정 불필요.
- **페이지네이션**: 전부 `PageResponse<T>` + `page`(0-base), `size`(기본 20) 쿼리 파라미터. 정렬은 최신순(`created_at DESC, pk DESC`).
- **상태 탭 필터**: 각 화면의 탭(전체/진행중/완료/취소 등)은 옵셔널 `status` 쿼리 파라미터로 수용. null이면 전체.
- **N+1 금지** (CLAUDE.md §12): 목록은 단일 JOIN 쿼리로 제목/썸네일/상대방 닉네임까지 한 번에 채운다. 이 조회는 **읽기 전용 프로젝션(read model)** 이므로, 핵심 도메인(trade·payment·bid)이라도 애그리거트 재구성 없이 전용 조회 Mapper/쿼리로 직접 JOIN 허용한다 (쓰기 경로의 애그리거트 규칙과 분리).
- **DTO 보안** (CLAUDE.md §11): 응답에 `pg_payment_key`, `pg_provider`, payer/payee 내부 키 등 민감정보 미포함.
- **트랜잭션**: 전부 `@Transactional(readOnly = true)`.

### Flyway 인덱스 (신규 마이그레이션 1개)

조회 컬럼 인덱스 현황을 ERD에서 확인한 결과:

| 테이블 | 필요한 인덱스 | 현재 | 조치 |
|---|---|---|---|
| `post` | `(member_id, created_at)` | `idx_post_status_created`만 있음 | **추가 필요** |
| `bid` | `(member_id, created_at)` | `idx_bid_auction_*`만 있음 | **추가 필요** |
| `trade` | provider/receiver | `idx_trade_provider_status`, `idx_trade_receiver_status` 존재 | 그대로 사용 ✓ |
| `payment` | payer | `idx_payment_payer_status` 존재 | 그대로 사용 ✓ |

→ **`V4__add_mypage_list_indexes.sql`** 신규 추가 (적용된 V1~V3은 수정 금지, CLAUDE.md §1·§17.1):
```sql
CREATE INDEX idx_post_member_created ON post (member_id, created_at);
CREATE INDEX idx_bid_member_created  ON bid (member_id, created_at);
```
> 현재 마이그레이션: V1~V3. 다음 번호는 **V4**.

---

## T01 — 내 게시글 목록 (`MyPostsView`)

**도메인**: post (계층형)

```
GET /api/members/me/posts?status=&page=&size=
→ PostController.listMyPosts(@AuthMember Long memberId, status?, page, size)
→ PostService.listMyPosts(memberId, condition)
→ PostMapper.listByMember / countByMember
→ AuctionService.mapByPostIds (경매글 현재가/마감 보강, 1회 IN 조회)
→ PageResponse<PostListResponse> (기존 DTO 재사용)
```

- **요청**: `status`(옵셔널, `Post.Status` 탭 필터), `page`, `size`.
- **SQL**: `PostMapper.listByMember` = `SELECT ... FROM post WHERE member_id = #{memberId} [AND status = #{status}] AND status <> 'DELETED' ORDER BY created_at DESC, post_id DESC LIMIT #{size} OFFSET #{offset}`. `countByMember` 동일 조건 COUNT.
  - `DELETED`(작성자 논리삭제)는 기본 제외. `HIDDEN`은 노출 정책 확인 필요 — 본인 글이면 노출 권장.
- **응답 DTO**: 기존 `PostListResponse` 재사용 (경매글은 `AuctionService.mapByPostIds`로 현재가/즉시구매가/마감시각/입찰수 보강 — `PostService.list`와 동일).
- **구현 위치**: `PostController`에 핸들러 추가, `PostService.listMyPosts`, `PostMapper.listByMember/countByMember` + XML. `PostSearchCondition`에 `memberId` 필드를 추가하는 방식도 가능(재사용).
- **DoD 체크**: F-마이페이지/게시글, 페이지 응답 포맷, 본인 글만 노출.

---

## T02 — 내 입찰 목록 (`MyBidsView`)

**도메인**: auction (핵심 / 읽기 프로젝션은 전용 조회 허용)

```
GET /api/members/me/bids?status=&page=&size=
→ AuctionController.listMyBids(@AuthMember Long memberId, status?, page, size)
→ AuctionService.getMyBids(memberId, status, page, size)   (readOnly)
→ MyBidQueryMapper.listByMember / countByMember  (bid JOIN auction JOIN post)
→ PageResponse<MyBidResponse>
```

- **설계 결정 (중요)**: 한 경매에 동일 회원이 여러 번 입찰할 수 있으므로 **경매 단위로 그룹핑**해 "내가 참여한 경매 1행 = 내 최신/최고 입찰 + 결과 상태"를 보여준다.
  - 구현: `bid`를 member_id로 필터 후 auction_id 기준 최신 1건(또는 최고가 1건)만 선택하는 서브쿼리/GROUP BY. (단순 전체 입찰 나열을 원하면 PM 확인 — 기본은 그룹핑.)
- **요청**: `status`(옵셔널 — `WINNING`/`OUTBID`/`WON`/`LOST` 결과 탭), `page`, `size`.
- **SQL**: `bid b JOIN auction a ON b.auction_id=a.auction_id JOIN post p ON a.post_id=p.post_id WHERE b.member_id = #{memberId}` → `idx_bid_member_created` 사용. 그룹핑 시 auction_id별 최신 bid_id 서브쿼리.
- **응답 DTO** `MyBidResponse`: `auctionId`, `postId`, `title`, `thumbnailUrl`, `myBidPrice`, `bidStatus`(WINNING/OUTBID/WON/LOST), `currentPrice`, `auctionStatus`(OPEN/SOLD/FAILED…), `endAt`, `bidAt`. (PG/내부 키 미포함)
- **구현 위치**: `AuctionController.listMyBids`, `AuctionService.getMyBids`, 신규 읽기 Mapper(예: `auction/infrastructure/MyBidQueryMapper` + XML). 기존 `BidMapper`에 `listByMember`로 합쳐도 됨.
- **인덱스**: `idx_bid_member_created` 신규(§1).

---

## T03 — 내 거래 목록 (`MyTradesView`)

**도메인**: trade (핵심 / 읽기 프로젝션 전용 조회 허용)

```
GET /api/members/me/trades?role=&status=&page=&size=
→ TradeController.listMyTrades(@AuthMember Long memberId, role?, status?, page, size)
→ TradeService.getMyTrades(memberId, role, status, page, size)  (readOnly)
→ TradeQueryMapper.listByMember / countByMember  (trade JOIN post JOIN member 상대방)
→ PageResponse<MyTradeResponse>
```

- **"내 거래" 정의**: `provider_id = me OR receiver_id = me`. 나눔(provider=나눔자/receiver=수령자)·경매(provider=판매자/receiver=구매자) 모두 포함.
- **요청**:
  - `role`(옵셔널): `SELLER`(provider) / `BUYER`(receiver) — 판매/구매 탭 분리용.
  - `status`(옵셔널): `IN_TRADE`/`COMPLETED`/`CANCELED` 탭.
- **SQL 주의**: `WHERE provider_id=? OR receiver_id=?`는 두 인덱스를 OR로 못 살리는 경우가 있으니, provider 조건과 receiver 조건을 각각 인덱스 타는 **UNION ALL** 후 정렬 권장. (각각 `idx_trade_provider_status`/`idx_trade_receiver_status` 사용.) `role` 지정 시엔 한쪽만 조회.
- **응답 DTO** `MyTradeResponse`: `tradeId`, `postId`, `title`, `thumbnailUrl`, `tradeType`(DONATION/AUCTION), `myRole`(SELLER/BUYER), `counterpartNickname`, `finalPrice`, `status`, `createdAt`, `completedAt?`, `canceledAt?`. 상대방 닉네임은 trade의 반대편 member_id를 JOIN.
- **구현 위치**: `TradeController.listMyTrades`, `TradeService.getMyTrades`(읽기), 신규 `trade/infrastructure/TradeQueryMapper` + XML(애그리거트 우회 읽기 프로젝션 — `TradeMapper`의 FOR UPDATE 쓰기 경로와 분리).
- **인덱스**: 기존 provider/receiver 인덱스 재사용 ✓.

---

## T04 — 내 결제·정산 내역 (`MyPaymentsView`)

**도메인**: payment (핵심 / 읽기 프로젝션 전용 조회 허용)

```
GET /api/members/me/payments?role=&status=&page=&size=
→ PaymentController.listMyPayments(@AuthMember Long memberId, role?, status?, page, size)
→ PaymentService.getMyPayments(memberId, role, status, page, size)  (readOnly)
→ PaymentQueryMapper.listByMember / countByMember  (payment JOIN auction JOIN post)
→ PageResponse<MyPaymentResponse>
```

- **"내 결제" 정의**:
  - 기본(구매자 관점): `payer_id = me` — 내가 입찰가로 보관(HELD)·환불(REFUNDED)·정산완료(SETTLED)된 결제.
  - 판매자 정산 관점(옵션): `payee_id = me` — `role=PAYEE`로 정산 받은 내역. **기본은 payer, payee는 옵션** (PM 확인).
- **요청**: `role`(옵셔널 `PAYER`/`PAYEE`, 기본 PAYER), `status`(옵셔널 `HELD`/`SETTLED`/`REFUNDED`), `page`, `size`.
- **SQL**: `payment pm JOIN auction a ON pm.auction_id=a.auction_id JOIN post p ON a.post_id=p.post_id WHERE pm.payer_id = #{memberId} [AND pm.status=#{status}]` → `idx_payment_payer_status` 사용.
- **응답 DTO** `MyPaymentResponse`: `paymentId`, `postId`, `title`, `thumbnailUrl`, `amount`, `status`(HELD/SETTLED/REFUNDED), `refundReason?`(OUTBID/TRADE_CANCELED), `tradeId?`, `createdAt`. **`pg_payment_key`·`pg_provider` 절대 미포함** (CLAUDE.md §11).
- **구현 위치**: `PaymentController`(현재 컨트롤러 없음 — 신규), `PaymentService.getMyPayments`(읽기), 신규 `payment/infrastructure/PaymentQueryMapper` + XML.
- **인덱스**: 기존 `idx_payment_payer_status` 재사용 ✓ (payee 옵션 채택 시 `idx_payment_payee_*` 추가 검토).

---

## 2. 작업 요약 & 순서

| 태스크 | 엔드포인트 | 신규 Mapper 쿼리 | 신규 DTO | 인덱스 |
|---|---|---|---|---|
| T01 MyPosts | `GET /api/members/me/posts` | `PostMapper.listByMember/countByMember` | (재사용 `PostListResponse`) | `idx_post_member_created` |
| T02 MyBids | `GET /api/members/me/bids` | `MyBidQueryMapper.listByMember/countByMember` | `MyBidResponse` | `idx_bid_member_created` |
| T03 MyTrades | `GET /api/members/me/trades` | `TradeQueryMapper.listByMember/countByMember` | `MyTradeResponse` | 기존 재사용 |
| T04 MyPayments | `GET /api/members/me/payments` | `PaymentQueryMapper.listByMember/countByMember` | `MyPaymentResponse` | 기존 재사용 |

**권장 구현 순서**: T01(가장 단순, post 계층형) → T03(인덱스 준비됨) → T04(인덱스 준비됨) → T02(그룹핑 로직으로 가장 복잡).

**공통 선행**: `V4__add_mypage_list_indexes.sql` 추가 → `@MapperScan` 신규 query mapper 패키지 포함 확인.

## 3. 후속 (이 스펙 범위 밖, 메모)

- **프론트**: 각 화면용 `composables/useMyPage*.ts`(또는 도메인별 composable 확장) + `types/*` 추가, 라우터 `/me/posts`·`/me/bids`·`/me/trades`·`/me/payments` 등록, "준비중 메뉴"를 실제 라우팅으로 교체. (code-graph member §150)
- **체크리스트 동기화**: 구현 완료 시 `docs_taesun/구현_체크리스트_최태선_프론트엔드.md` §81 + `docs/구현_체크리스트_프론트엔드.md` 짝 파일을 함께 `[x]` 처리.
- **code-graph 갱신**: 배선 추가 후 post/auction/trade/payment + member 앵커 섹션에 `/api/members/me/**` 조회 엔드포인트 반영.

## 4. PM 확인 필요 (에스컬레이션)

- [ ] T02 `MyBids`: 경매 단위 그룹핑(권장) vs 전체 입찰 나열 — 어느 쪽?
- [ ] T04 `MyPayments`: 판매자 정산내역(payee)도 한 화면에서 보여줄지, 아니면 payer만?
- [ ] T01 `MyPosts`: `HIDDEN`(관리자 숨김) 본인 글 노출 여부.
