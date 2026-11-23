# Sprint 구현 스펙 — 경매 입찰자 수 표시 · 입찰 현황 열람 분리 · 나눔 베푼횟수 표시

> 대상: Codex 단독 구현용. 기능 #3 / #4 / #5 를 하나의 스프린트로 묶는다.
> 작성 기준: `docs/code-graph.md`(as-built) + 실제 소스 확인. 파일/메서드명은 모두 현재 코드 기준.
> 패키지 루트: `com.ssafy.nanum`. 매퍼 XML: `src/main/resources/mapper/<domain>/*.xml`.

---

## 목표

- **관련 F##**
  - F37 경매 상세 조회(현재 최고가·입찰 수·마감·즉시구매가) → **입찰자 수(distinct)** 추가 노출
  - F38~F42 입찰/최고가 갱신(OUTBID 로그) → 입찰 현황을 판매자·관전자도 열람 가능하게 분리
  - F28 신청자 대기열 조회 / F29 신청자 선택 → 후보별 **베푼 나눔 건수** 표시 + 클라이언트 정렬
- **관련 R##**
  - R10/R11/R12 입찰 검증(현황 라벨 의미 유지), R22 상위 입찰 시 직전 입찰자 환불(=OUTBID "밀려남" 로그의 근거)
  - R04 나눔 신청 순서 저장(기본 정렬), R05 한 명만 선택, R08 나눔 완료 시 온도 증가(= "베푼 나눔" = provider 로서 COMPLETED 된 DONATION 거래)
- **기술 스택 제약**
  - MyBatis (JPA 금지) · 메서드 1개 = SQL 1개 · `#{}` 바인딩
  - 핵심 도메인(auction·donation)은 전술 DDD 레이어: `controller → application(@Transactional) → domain(Repo 인터페이스) → infrastructure(RepoImpl → Mapper → XML)`
  - 조회 경로는 `@Transactional(readOnly = true)` (이미 AuctionService/DonationService 클래스 레벨에 적용됨)
  - 프론트: Vue 3 `<script setup lang="ts">`, composable 이 API 계층, WS/STOMP 는 apiFetch 밖
- **함정 회피 (필수)**
  - #3 입찰자 수 집계는 **조회성**이다. 입찰 트랜잭션의 `FOR UPDATE` 경로(`AuctionMapper.xml` / `BidMapper.findWinningByAuctionForUpdate`)를 절대 건드리지 말 것. 카운트는 브로드캐스트 시점(AFTER_COMMIT 리스너)과 상세 조회 시점에 **별도 COUNT 쿼리**로 수행.
  - `auction.winner_id` 컬럼 없음(§14) — 본 스프린트는 낙찰자 조회와 무관하므로 영향 없음.
  - 결제는 입찰 단위(§14) — 본 스프린트는 결제/지갑 미터치(읽기만). 환불 로직 변경 금지.

---

## 현재 코드 사실 (as-built, 확인 완료)

| 항목 | 현황 |
|---|---|
| 경매 상세 응답 | `post` 도메인의 `PostDetailResponse.auction` = `PostAuctionResponse`(auctionId, startPrice, currentPrice, buyNowPrice, bidUnit, endAt, status, **bidCount**). 별도 AuctionDetail DTO 없음 |
| 경매 상세 조립 | `PostService.getDetail(postId, viewerMemberId)` → `findAuction(post)` → `PostDetailResponse.from(...)` (post 패키지) |
| distinct 입찰자 | `BidMapper.listDistinctBidderIds`(List<Long> 반환) + XML `SELECT DISTINCT member_id ...` 이미 존재. **COUNT 쿼리는 없음** |
| AuctionRepository | `listDistinctBidderIds(Long)` 존재. **count 메서드 없음** |
| 입찰 브로드캐스트 | `AuctionEventListener.handle(BidPlaced/BuyNowConfirmed)` → `/topic/auction/{id}` 에 `AuctionBidBroadcast`(auctionId, postId, currentPrice, eventType) 전송 |
| 입찰 이력 조회 엔드포인트 | `GET /api/auctions/{auctionId}/bids` (`AuctionController.listBids`, **@AuthMember 없음 = 본인 검증 없이 인증 사용자 누구나**, 판매자 포함 호출 가능) → `PageResponse<BidHistoryResponse>` |
| 프론트 경매 상세 | `AuctionDetailView.vue` — **WS 미구독, load() 폴링만**. `isOwner` 분기로 판매자엔 "내가 등록한 경매입니다." 문구 + 입찰/즉시구매 버튼 숨김. "입찰 내역" 섹션은 이미 owner 여부와 무관하게 노출 중 |
| 프론트 입찰 이력 | `BidHistoryView.vue` (`/posts/:postId/auction/bids`), `useAuction.fetchBidHistory` |
| 프론트 auction 타입 | `types/auction.ts` — `BidConfirmResult`, `BidHistoryItem`, `BUY_NOW...`. WS 브로드캐스트 타입 없음 |
| 신청자 대기열 | `DonationService.getWaitingApplicants` → `ShareApplicantResponse`(applicationId, memberId, nickname, profileImageUrl, temperature, message, appliedAt). member 는 `memberService.listByIds` 1회 IN 조회로 N+1 회피 |
| 후보 베푼횟수 | **집계 쿼리 없음**. trade 테이블에 provider_id/receiver_id/trade_type/status 존재(COMPLETED + DONATION + provider = 베푼 횟수) |
| 프론트 신청자 화면 | `ApplicantsView.vue` — 이미 `sortMode`('APPLIED'|'TEMPERATURE') 클라이언트 정렬 + 정렬 탭 보유. `ShareApplicant` 타입 사용 |

---

## 태스크 목록

### 기능 #3 — 경매 입찰자 수(distinct) 표시

#### T01: distinct 입찰자 COUNT 매퍼 추가
**레이어**: Infrastructure (Mapper + XML)
**파일 경로**:
- `src/main/java/com/ssafy/nanum/auction/infrastructure/BidMapper.java`
- `src/main/resources/mapper/auction/BidMapper.xml`

**구현 내용**:
- `BidMapper` 에 `long countDistinctBidders(@Param("auctionId") Long auctionId);` 추가.
- XML 에 SELECT 추가 (ID 리스트를 메모리로 끌어와 size() 세지 말 것 — DB 에서 COUNT DISTINCT):
  ```sql
  <select id="countDistinctBidders" resultType="long">
      SELECT COUNT(DISTINCT member_id)
      FROM bid
      WHERE auction_id = #{auctionId}
  </select>
  ```
**비즈니스 규칙**: F37(입찰 수와 별개의 "입찰자 수"). 누적 입찰 횟수가 아닌 distinct member 수.
**완료 기준**:
  - [ ] `countByAuction`(=누적 입찰 건수)과 `countDistinctBidders`(=고유 입찰자) 가 서로 다른 쿼리로 공존
  - [ ] 같은 사람이 2번 입찰해도 1로 집계됨

#### T02: AuctionRepository 에 count 메서드 노출
**레이어**: Domain(인터페이스) + Infrastructure(구현체)
**파일 경로**:
- `src/main/java/com/ssafy/nanum/auction/domain/AuctionRepository.java`
- `src/main/java/com/ssafy/nanum/auction/infrastructure/AuctionRepositoryImpl.java`

**구현 내용**:
- 인터페이스에 `long countDistinctBidders(Long auctionId);` 추가.
- `AuctionRepositoryImpl` 에서 `bidMapper.countDistinctBidders(auctionId)` 위임.
**완료 기준**:
  - [ ] application 레이어가 Mapper 직접 호출하지 않고 Repository 만 사용(§10)

#### T03: AuctionService 에 입찰자 수 조회 메서드 추가
**레이어**: Application (`@Transactional(readOnly=true)` — 클래스 레벨 적용됨)
**파일 경로**: `src/main/java/com/ssafy/nanum/auction/application/AuctionService.java`
**구현 내용**:
- `public long countDistinctBidders(Long auctionId)` 추가 → `auctionRepository.countDistinctBidders(auctionId)` 반환.
- (선택) 입력 auctionId null 가드는 호출부에서 보장되므로 불필요.
**비즈니스 규칙**: 조회 전용 — 입찰 트랜잭션·FOR UPDATE 미접근.
**완료 기준**:
  - [ ] 별도 트랜잭션/락 없이 단일 COUNT 만 수행

#### T04: 경매 상세 응답에 `bidderCount` 필드 추가
**레이어**: DTO (post 도메인) + Application(post)
**파일 경로**:
- `src/main/java/com/ssafy/nanum/post/dto/PostAuctionResponse.java`
- `src/main/java/com/ssafy/nanum/post/service/PostService.java`

**구현 내용**:
- `PostAuctionResponse` 레코드에 `Integer bidderCount` (또는 `Long`) 필드 추가. 위치는 `bidCount` 바로 뒤 권장.
- `PostAuctionResponse.from(Auction auction)` 시그니처에 `bidderCount` 인자를 추가하거나, `from(Auction auction, long bidderCount)` 오버로드 추가.
  - auction == null 이면 기존처럼 `null` 반환(분기 유지).
- `PostService.getDetail(...)` 와 `getDetailWithoutIncrement(...)` 두 곳에서:
  - auction 이 non-null 일 때만 `auctionService.countDistinctBidders(auction.getAuctionId())` 호출해 값 주입.
  - auction null 이면 count 호출 생략(불필요 쿼리 방지).
- `PostDetailResponse.from(...)` 가 `PostAuctionResponse.from(auction, bidderCount)` 를 호출하도록 시그니처 조정. (PostDetailResponse.from 에 bidderCount 파라미터 추가 또는 PostService 에서 미리 PostAuctionResponse 를 만들어 넘기는 방식 중 택1 — **아래 [설계 결정 필요] 참조**)

**비즈니스 규칙**: F37 — 상세에서 입찰자 수 노출.
**완료 기준**:
  - [ ] `GET /api/posts/{postId}` 응답 `auction.bidderCount` 노출
  - [ ] 나눔글/일반글(auction null)에서 NPE 없이 `auction: null`
  - [ ] 응답 DTO 에 내부 키/민감정보 없음(§8)

> **[설계 결정 필요] T04 배선 위치** — `bidderCount` 를 (a) `PostService` 에서 COUNT 후 `PostAuctionResponse` 를 조립해 `PostDetailResponse.from` 에 완성형으로 넘길지, (b) `PostDetailResponse.from` 시그니처에 `long bidderCount` 를 추가할지. post→auction 단방향 의존은 이미 있으므로(`PostService` 가 `auctionService` 주입) 둘 다 가능. 호출처가 `from` 2곳뿐이라 영향 작음. **권장: (a)** — DTO 정적 팩토리에 도메인 외 집계값 파라미터가 늘어나는 것을 막음. arch-consultant 1줄 확인 권장.

#### T05: 입찰 브로드캐스트에 `bidderCount` 포함
**레이어**: DTO + Application(auction 이벤트 리스너)
**파일 경로**:
- `src/main/java/com/ssafy/nanum/auction/dto/AuctionBidBroadcast.java`
- `src/main/java/com/ssafy/nanum/auction/application/AuctionEventListener.java`

**구현 내용**:
- `AuctionBidBroadcast` 레코드에 `Long bidderCount` 추가 (기존: auctionId, postId, currentPrice, eventType).
- `AuctionEventListener.handle(BidPlaced)` / `handle(BuyNowConfirmed)` 에서 브로드캐스트 생성 직전에 `long bidderCount = auctionService.countDistinctBidders(event.auctionId());` 호출해 payload 에 포함.
  - 이 리스너는 `@TransactionalEventListener(AFTER_COMMIT)` 이라 입찰 커밋 이후 실행 → 락 경로와 분리됨(함정 회피 충족).
  - `auctionService` 는 이미 리스너에 주입돼 있음(현재 `listDistinctBidderIds` 호출 중).
- (참고) `AuctionExtendedBroadcast` 는 이번 범위 아님 — 손대지 말 것.
**비즈니스 규칙**: F38~F42 입찰 실시간 반영. R22(OUTBID 발생도 동일 채널).
**완료 기준**:
  - [ ] `/topic/auction/{id}` 입찰/즉시구매 메시지에 `bidderCount` 포함
  - [ ] 브로드캐스트가 AFTER_COMMIT 에서만 발생(입찰 트랜잭션 내 COUNT 추가 금지)

#### T06 (프론트): 경매 상세에 입찰자 수 표시 + WS 실시간 반영
**레이어**: View + types + composable
**파일 경로**:
- `frontend/app/src/types/auction.ts`
- `frontend/app/src/types/post.ts` (PostAuction 타입에 `bidderCount` 추가 — 확인 필요: PostAuction 인터페이스 위치)
- `frontend/app/src/views/AuctionDetailView.vue`
- (신규) `frontend/app/src/composables/useAuction.ts` 또는 신규 WS 헬퍼

**구현 내용**:
- `types/post.ts` 의 경매 상세 타입(`PostDetail.auction`)에 `bidderCount: number` 추가.
- `types/auction.ts` 에 WS 브로드캐스트 타입 추가:
  ```ts
  export interface AuctionBidBroadcast {
    auctionId: number
    postId: number
    currentPrice: number
    eventType: 'BID_PLACED' | 'BUY_NOW_CONFIRMED'
    bidderCount: number
  }
  ```
- `AuctionDetailView.vue`:
  - `panel__meta` 에 `<span>입찰자 {{ bidderCount }}명</span>` 추가(기존 "입찰 N건" 옆). 초기값은 `auction.bidderCount`.
  - `/topic/auction/{auctionId}` STOMP 구독 추가 → 메시지 수신 시 `currentPrice`, `bidderCount`, `bidCount`(메시지에 있으면) 로컬 갱신 + 최근 입찰 목록 refetch.
    - WS 연결은 기존 `useChat.ts` 의 `createChatSocket` 패턴 참고(SockJS+STOMP). **공통 STOMP 헬퍼가 있으면 재사용**, 없으면 auction 전용 `createAuctionSocket(auctionId, onMessage)` 추가.
  - `onBeforeUnmount` 에서 구독 해제.
**비즈니스 규칙**: F37 표시 + F42 실시간.
**완료 기준**:
  - [ ] 상세 진입 시 입찰자 수 표시(REST 초기값)
  - [ ] 타 사용자가 입찰하면 새로고침 없이 입찰자 수/현재가 갱신
  - [ ] 컴포넌트 unmount 시 WS 정리(누수 없음)

> **[설계 결정 필요] T06 WS 도입 범위** — 현재 AuctionDetailView 는 폴링(`load()`)만 한다. (a) 이번에 `/topic/auction` 실시간 구독을 도입할지, (b) MVP 로 REST 초기값만 표시하고 실시간은 폴링 유지할지. 백엔드 T05 로 브로드캐스트 payload 는 준비되므로 프론트만의 결정. **권장: (a)** 경매 특성상 실시간 가치가 큼. 단, 공통 STOMP 헬퍼 부재 시 작업량 증가 → arch-consultant/PM 확인. (b) 선택 시 T05 는 그대로 두고 T06 은 표시만 구현.

---

### 기능 #4 — 입찰 현황 열람 권한/구조 분리 (판매자·관전자 열람 가능)

> 백엔드는 **이미 충족**. `GET /api/auctions/{auctionId}/bids` 에 `@AuthMember`/소유자 검증이 없어 인증 사용자 누구나(판매자 포함) 호출 가능. 따라서 주 작업은 프론트 구조 분리.

#### T07 (백엔드 검토만): 입찰 이력 읽기 엔드포인트 재사용 확인
**레이어**: Controller(검토)
**파일 경로**: `src/main/java/com/ssafy/nanum/auction/controller/AuctionController.java`
**구현 내용**:
- 신규 엔드포인트 **추가 불필요**. 기존 `listBids` 재사용.
- 확인 항목:
  - 비로그인 접근 정책: 현재 화이트리스트(§9)에 `/api/auctions/**` 없음 → **인증 필요**. 요구사항이 "로그인 누구나"이므로 부합. (비로그인 관전 허용이 필요하면 별도 결정 — 아래 [설계 결정 필요])
**완료 기준**:
  - [ ] 판매자가 `GET /api/auctions/{id}/bids` 호출 시 200 (FORBIDDEN 아님) — 코드상 검증 없음 확인
  - [ ] 신규 코드 0줄(재사용 확정 시)

> **[설계 결정 필요] T07 비로그인 관전** — 요구사항은 "로그인 누구나". 비로그인 관전까지 허용하려면 SecurityConfig 화이트리스트에 `GET /api/auctions/{id}/bids` 추가 필요. **현 스펙은 '로그인 사용자' 기준으로 추가 변경 없음**. 비로그인 허용은 PM 확인 후 별도 처리.

#### T08 (프론트): 입찰 현황을 읽기 전용 패널로 분리
**레이어**: View (+ 선택: 신규 컴포넌트)
**파일 경로**:
- `frontend/app/src/views/AuctionDetailView.vue`
- (선택 신규) `frontend/app/src/components/auction/BidStatusPanel.vue`

**구현 내용**:
- 현재 "입찰 내역" 섹션(최근 3건 + 전체보기) + 입찰자 수 + 현재가 추이를 **"입찰 현황" 읽기 전용 패널**로 묶는다. 이 패널은 `isOwner` 와 무관하게 항상 렌더.
- 액션 영역(`action-bar`)만 권한 분기:
  - `isOwner` → 입찰/즉시구매 버튼 미노출, "내가 등록한 경매입니다." 유지(현재 동작 유지) + 현황 패널은 그대로 노출.
  - 비소유 + 로그인 → 기존 입찰/즉시구매 버튼.
  - 비로그인 → 현황은 표시, 액션은 로그인 유도(`requireLogin`).
- "밀려남(OUTBID)" 로그: `BidHistoryItem.status` 의 `OUTBID` 라벨('밀려남', 이미 `BID_STATUS_LABEL` 존재)을 현황 리스트에서 그대로 표시. 별도 API 불필요.
- `BidHistoryView.vue` 는 그대로 두되(전체 이력 페이지), 판매자도 "전체 보기"로 진입 가능한지 확인(현재 `goHistory` 는 owner 분기 없음 → 이미 가능).
**비즈니스 규칙**: F38~F42 현황은 정보성 — 누구나 열람. 입찰 액션만 R12(판매자 입찰 금지)로 제한.
**완료 기준**:
  - [ ] 판매자 계정으로 경매 상세 진입 시 입찰 현황(최고가/밀려남 로그/입찰자 수) 정상 노출
  - [ ] 판매자에게 입찰 버튼 미노출, 현황만
  - [ ] 참여자/관전자도 현황 열람 가능
  - [ ] "입찰하기" 액션과 현황 표시가 코드상 분리됨(현황이 액션 가드에 묶이지 않음)

---

### 기능 #5 — 나눔 신청자 선택 화면에 베푼 나눔횟수 표시 + 정렬

#### T09: 후보 베푼횟수(provider 완료 DONATION 건수) 집계 매퍼
**레이어**: Infrastructure (Mapper + XML) — donation 도메인 조회용
**파일 경로**:
- `src/main/java/com/ssafy/nanum/donation/infrastructure/DonationQueryMapper.java`
- `src/main/resources/mapper/donation/DonationQueryMapper.xml`

**구현 내용**:
- "베푼 나눔" 정의: `trade` 테이블에서 `trade_type='DONATION' AND status='COMPLETED' AND provider_id = 후보memberId` 인 건수. (받은 횟수 아님 = receiver 아님)
- N+1 회피를 위해 **memberId 리스트 IN 집계 1회**:
  ```java
  List<MemberDonationCountRow> countGivenDonationsByMemberIds(@Param("memberIds") List<Long> memberIds);
  ```
  - 반환 행: `{ memberId, givenCount }`. (신규 작은 row DTO 또는 `Map<String,Object>` 대신 명시적 record 권장: `donation/dto/MemberDonationCountRow` 또는 infra 패키지에 둠 — 아래 [설계 결정 필요])
- XML:
  ```sql
  <select id="countGivenDonationsByMemberIds" resultType="...MemberDonationCountRow">
      SELECT t.provider_id AS memberId, COUNT(*) AS givenCount
      FROM trade t
      WHERE t.trade_type = 'DONATION'
        AND t.status = 'COMPLETED'
        AND t.provider_id IN
        <foreach collection="memberIds" item="id" open="(" separator="," close=")">#{id}</foreach>
      GROUP BY t.provider_id
  </select>
  ```
  - `memberIds` 비어있으면 호출하지 말 것(빈 IN 절 방지) — 서비스에서 가드.
**비즈니스 규칙**: R08(나눔 완료 시 온도+) 와 동일 기준(거래 COMPLETED) 의 provider 측 카운트. F28 대기열 표시 보강.
**완료 기준**:
  - [ ] `trade_type=DONATION` 만 집계(경매 제외)
  - [ ] `status=COMPLETED` 만 집계(IN_TRADE/CANCELED 제외)
  - [ ] provider 기준(준 사람)만, receiver(받은 사람) 제외
  - [ ] 단일 쿼리(후보 N명에 대해 쿼리 N번 금지 — N+1 방지, §12)
  - [ ] `#{}` 바인딩(SQL injection 없음, §11)

> **[설계 결정 필요] T09 도메인 경계** — donation 컨텍스트가 `trade` 테이블을 직접 SELECT 하는 것은 §10 "도메인 간 Mapper 직접 호출 금지"와 충돌 소지. 두 안:
> - (a) **DonationQueryMapper 가 trade 테이블 JOIN/집계**(읽기 전용 통계라 실무상 흔함) — 구현 단순.
> - (b) **TradeService 에 `countGivenDonationsByMemberIds` 조회 API 추가** 후 DonationService 가 호출(컨텍스트 경계 준수). post→trade 처럼 PostService 도 tradeQueryMapper 를 쓰는 선례 있음(단 그건 post 패키지 내). 정석은 (b).
> **권장: (b)** — `trade` 는 핵심 도메인이고 소유 테이블이므로 조회도 trade 쪽 서비스/QueryMapper(`TradeQueryMapper`)에 두고 DonationService 가 `TradeService` 를 호출. arch-consultant 확인 필요. (b) 채택 시 T09 파일 경로는 `trade/infrastructure/TradeQueryMapper.java` + `mapper/trade/TradeQueryMapper.xml` 로 이동.

#### T10: 응답 DTO 에 `donationGivenCount` 추가 + 서비스 보강
**레이어**: DTO + Application(donation)
**파일 경로**:
- `src/main/java/com/ssafy/nanum/donation/dto/ShareApplicantResponse.java`
- `src/main/java/com/ssafy/nanum/donation/application/DonationService.java`

**구현 내용**:
- `ShareApplicantResponse` 레코드에 `Integer donationGivenCount`(또는 `Long`) 필드 추가(message/appliedAt 부근).
- `DonationService.getWaitingApplicants`:
  - 기존 `memberIds`(이미 추출됨) 로 베푼횟수 집계 1회 호출(T09).
  - `Map<Long, Long> givenByMember` 로 변환 후 응답 매핑 시 `givenByMember.getOrDefault(memberId, 0L)` 주입.
  - 집계 결과에 없는 후보는 0 (한 번도 안 베푼 사람).
**비즈니스 규칙**: F28/F29 선택 판단 보조 정보.
**완료 기준**:
  - [ ] `GET /api/posts/{postId}/share-applications` 응답 각 항목에 `donationGivenCount`
  - [ ] 후보 N명에 대해 집계 쿼리 1회만 실행(N+1 없음)
  - [ ] 베푼 이력 없는 후보는 0

#### T11 (프론트): 베푼횟수 표시 + 나눔횟수 정렬 버튼
**레이어**: View + types
**파일 경로**:
- `frontend/app/src/types/donation.ts` (`ShareApplicant` 인터페이스에 `donationGivenCount: number` 추가)
- `frontend/app/src/views/ApplicantsView.vue`

**구현 내용**:
- `ShareApplicant` 타입에 `donationGivenCount: number` 추가.
- `ApplicantsView.vue`:
  - `applicant-card__meta` 또는 head 부근에 `나눔 {{ applicant.donationGivenCount }}회` 배지 표시.
  - `SortMode` 에 `'DONATION'` 추가 → 정렬 탭 "나눔순"(또는 "베푼순") 버튼 추가.
  - `sortedApplicants` computed 에 분기 추가:
    ```ts
    if (sortMode.value === 'DONATION')
      return copied.sort((a, b) => (b.donationGivenCount ?? 0) - (a.donationGivenCount ?? 0))
    ```
  - 기본 정렬은 기존 'APPLIED'(신청순, R04) 유지.
**비즈니스 규칙**: 정렬은 클라이언트(후보 수 적음). 서버 정렬 불필요.
**완료 기준**:
  - [ ] 각 후보 카드에 베푼 나눔횟수 표시
  - [ ] "나눔순" 정렬 버튼 동작(내림차순)
  - [ ] 기본/신청순/온도순 기존 동작 회귀 없음

---

## API 설계 (신규/변경 엔드포인트)

| Method | Path | Auth | 변경 | Request | Response |
|--------|------|------|------|---------|---------|
| GET | `/api/posts/{postId}` | 화이트리스트(비로그인 OK) | **응답 변경** | — | `PostDetailResponse.auction.bidderCount` 추가 |
| GET | `/api/auctions/{auctionId}/bids` | 로그인(인증) | **재사용(무변경)** | `page,size` | `PageResponse<BidHistoryResponse>` (기존) |
| GET | `/api/posts/{postId}/share-applications` | 로그인(작성자) | **응답 변경** | — | `List<ShareApplicantResponse>` 에 `donationGivenCount` 추가 |
| WS | `/topic/auction/{auctionId}` | STOMP | **payload 변경** | — | `AuctionBidBroadcast` 에 `bidderCount` 추가 |

> 신규 REST 엔드포인트 없음. 변경은 모두 기존 응답 필드 추가/페이로드 확장.

---

## Mapper XML 대상 SQL 목록

1. **`BidMapper.xml` — `countDistinctBidders`** (T01)
   `SELECT COUNT(DISTINCT member_id) FROM bid WHERE auction_id = #{auctionId}`
2. **베푼 나눔 집계 — `countGivenDonationsByMemberIds`** (T09, [설계 결정 필요]에 따라 `DonationQueryMapper.xml` 또는 `TradeQueryMapper.xml`)
   `SELECT provider_id AS memberId, COUNT(*) AS givenCount FROM trade WHERE trade_type='DONATION' AND status='COMPLETED' AND provider_id IN (<foreach>) GROUP BY provider_id`

> 두 쿼리 모두 **조회 전용 · 락(FOR UPDATE) 없음**. 입찰/거래 트랜잭션 락 경로와 분리.

---

## 주의사항 (함정 포인트 — CLAUDE.md §14/§7/§10/§12)

- **#3 입찰자 수는 조회성**: 입찰 동시성 경로(`AuctionMapper.xml` FOR UPDATE, `BidMapper.findWinningByAuctionForUpdate`)에 COUNT 를 끼워넣지 말 것. 브로드캐스트(AFTER_COMMIT 리스너)·상세 조회 시점에 별도 COUNT.
- **distinct vs 누적**: `bidCount`(=누적 입찰, 기존)와 `bidderCount`(=고유 입찰자, 신규)는 다른 값. 프론트에서 라벨 혼동 주의("입찰 N건" vs "입찰자 N명").
- **도메인 경계(§10)**: donation 이 trade 테이블을 직접 읽는 것 vs TradeService 경유 — T09 [설계 결정 필요]. 핵심 도메인의 application 은 Mapper 직접 호출 금지(Repository/상대 Service만).
- **N+1(§12)**: 베푼횟수·입찰자 수 모두 목록/단건 한 번에 집계. 후보별 루프 쿼리 금지.
- **빈 IN 절**: `memberIds` 비었을 때 `countGivenDonationsByMemberIds` 호출 금지(서비스 가드). `getWaitingApplicants` 는 이미 `waiting.isEmpty()` early return 보유 — 그 분기 안에서만 집계 호출되도록.
- **NPE**: 나눔글/일반글은 auction null → `bidderCount` 조회/주입 스킵.
- **응답 안전(§8/§11)**: 추가 필드는 카운트(숫자)뿐 — 민감정보 없음. `#{}` 바인딩 유지.
- **OUTBID 로그 의미(R22)**: "밀려남"은 상위 입찰로 직전 최고가가 OUTBID 된 것 = 환불 발생 근거. 현황 패널은 표시만, 환불/상태 로직은 절대 변경 금지.
- **회귀 방지**: `ApplicantsView` 기존 정렬(APPLIED/TEMPERATURE), `AuctionDetailView` 기존 owner 분기·BidModal·즉시구매 동작 유지.

---

## 작업량 / 분류 요약

| 구분 | 태스크 | 규모 |
|---|---|---|
| 백엔드 #3 | T01~T05 | 소~중 (COUNT 쿼리 1개, 메서드 위임, DTO/리스너 필드 추가) |
| 백엔드 #4 | T07 | 매우 소 (검토·재사용, 신규 코드 0줄 목표) |
| 백엔드 #5 | T09~T10 | 소~중 (집계 쿼리 1개 + DTO 필드 + 서비스 매핑) |
| 프론트 #3 | T06 | 중 (입찰자 수 표시 + [선택]WS 실시간 도입) |
| 프론트 #4 | T08 | 중 (현황 패널 분리 + 권한 분기 재구성) |
| 프론트 #5 | T11 | 소 (필드 표시 + 정렬 탭 1개 추가, 기존 정렬 패턴 재사용) |

**합계**: 백엔드 7태스크(주로 소), 프론트 3태스크(중2·소1).

## `[설계 결정 필요]` 항목 (arch-consultant 검토 권장)

1. **T04** — `bidderCount` 배선 위치(PostService 조립 vs PostDetailResponse.from 시그니처 확장). 권장 (a).
2. **T06** — 경매 상세 WS 실시간 도입 여부(현재 폴링). 권장 (a) 도입, 공통 STOMP 헬퍼 유무가 작업량 좌우.
3. **T07** — 비로그인 관전 허용 여부(현 스펙은 '로그인 사용자' 기준, 추가 변경 없음).
4. **T09** — 베푼횟수 집계 도메인 경계(donation 이 trade 직접 읽기 vs TradeService 경유). 권장 (b) TradeService 경유.
