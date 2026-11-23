# DDD 설계서 — 나눔·경매 기반 중고거래 플랫폼

> 본 문서는 `기능명세서_수정본.md`(F01~F121, R01~R32) 와 `ERD_수정본.md`(18개 테이블) 를 기반으로
> 이 프로젝트의 도메인 주도 설계(DDD) 적용 방침을 정의한다.
> 구현 시 `백엔드_아키텍처.md` 와 함께 읽으며, 두 문서가 충돌하면 **본 문서의 도메인 모델 정의가 우선**한다.

---

## 1. 적용 범위와 원칙

이 프로젝트는 DDD를 **선택적으로** 적용한다. 모든 패턴을 전면 도입하지 않는다.

| 구분 | 적용 여부 | 내용 |
| --- | --- | --- |
| 전략적 DDD | **전 도메인 적용** | 서브도메인 분류, 바운디드 컨텍스트, 컨텍스트 맵, 유비쿼터스 언어 |
| 전술적 DDD | **핵심 4개 컨텍스트만** | 애그리거트·엔티티·값 객체·도메인 이벤트·리포지토리 — 경매/나눔/거래/결제 |
| 풀 DDD | **도입하지 않음** | 헥사고날(포트&어댑터) 아키텍처, 안티커럽션 레이어(ACL) 전용 클래스 |

**왜 선택적인가**
- MyBatis는 JPA와 달리 영속성 생명주기를 관리하지 않는다. 모든 도메인을 리치 모델로 만들면 리포지토리 매핑 보일러플레이트만 폭증한다.
- 단순 CRUD 도메인(회원/공지/신고 등)에 애그리거트를 강제하면 비용만 늘고 얻는 게 없다.
- **복잡도가 가치 있는 곳에만 투자한다**: 동시성·상태 전이·불변식이 몰린 경매/나눔/거래/결제.

**핵심 원칙**
1. 비즈니스 규칙(R01~R32)은 가능한 한 **도메인 객체 안**에서 강제한다. (핵심 도메인 한정)
2. 한 트랜잭션은 한 애그리거트만 수정한다. (예외는 §9에 명시)
3. 컨텍스트 간 통신은 직접 DB 접근이 아니라 **서비스 호출(동기)** 또는 **도메인 이벤트(비동기)** 로 한다.
4. 단순 도메인은 기존 계층형 구조를 그대로 유지한다. 일관성보다 비용 절감을 택한다.

---

## 2. 서브도메인 분류

서브도메인을 핵심/지원/일반으로 나눈다. 이 분류가 전술적 DDD 적용 대상을 결정한다.

| 서브도메인 | 분류 | 이유 | 전술적 DDD |
| --- | --- | --- | --- |
| 경매 | **Core** | 입찰 동시성·즉시구매·마감 — 서비스의 경쟁력이자 가장 복잡 | ✅ |
| 나눔 | **Core** | 신청자 선택의 원자적 일괄 전이 | ✅ |
| 거래 | **Core** | 나눔·경매·결제를 잇는 상태 머신의 중심 | ✅ |
| 결제 | **Core** | 금전 사고 직결. row 재사용·재시도 규칙 | ✅ |
| 카탈로그(게시글) | Supporting | 핵심 흐름을 받쳐주지만 대부분 CRUD | ❌ |
| 채팅 | Supporting | 거래 협의 채널. 실시간성은 인프라 문제에 가까움 | ❌ |
| 평판(온도/감사) | Supporting | 거래 완료의 부수 효과 | ❌ |
| 알림 | Supporting | 순수 다운스트림. 이벤트만 받아 적재 | ❌ |
| 회원/인증 | Generic | 어느 서비스에나 있는 일반 기능 | ❌ |
| 운영(신고/공지/관리자) | Generic | 백오피스. 도메인 고유성 낮음 | ❌ |

> **전술적 DDD 대상 = Core 4개 컨텍스트**(경매·나눔·거래·결제). 나머지는 §10의 계층형 방침을 따른다.

---

## 3. 바운디드 컨텍스트

총 10개. 각 컨텍스트는 하나의 모델·하나의 언어를 가지며, 패키지 경계와 1:1로 대응한다.

| # | 컨텍스트 | 패키지 | 책임 | 소유 테이블 | 전술 DDD |
| --- | --- | --- | --- | --- | --- |
| 1 | 회원 (Membership) | `member` + `auth` | 가입·로그인·토큰·회원 상태/권한·온도 보유 | `member` | ❌ |
| 2 | 카탈로그 (Catalog) | `post` | 게시글·이미지·찜. 거래방식(나눔/경매) 선택 | `post`, `post_image`, `post_favorite` | ❌ |
| 3 | 나눔 (Donation) | `donation` | 나눔 신청·대기열·신청자 선택 | `donation_candidate` | ✅ |
| 4 | 경매 (Auction) | `auction` | 입찰·즉시구매·마감·낙찰/유찰 | `auction`, `bid` | ✅ |
| 5 | 거래 (Trade) | `trade` | 거래 상태 머신·결제 요청·완료·취소 | `trade` | ✅ |
| 6 | 결제 (Payment) | `payment` | PG 연동·결제 승인/실패/재시도 | `payment` | ✅ |
| 7 | 채팅 (Chat) | `chat` | 채팅방·메시지·읽음·실시간(WebSocket) | `chat_room`, `chat_room_read`, `message` | ❌ |
| 8 | 평판 (Reputation) | `temperature` | 온도 이력·감사 메시지 | `temperature_history`, `thanks_message` | ❌ |
| 9 | 알림 (Notification) | `notification` | 이벤트 수신·알림 적재·푸시 | `notification` | ❌ |
| 10 | 운영 (Operations) | `report` + `notice` + `admin` | 신고·공지·관리자 백오피스 | `report`, `notice` | ❌ |

**경계에 대한 메모**
- `auth` 는 별도 컨텍스트가 아니라 회원 컨텍스트 위의 응용 계층이다. `member` 테이블을 공유한다.
- 나눔·경매는 "거래 개시 방식"이 다를 뿐 둘 다 거래로 수렴하지만, **유비쿼터스 언어가 완전히 다르므로**(신청/대기열 vs 입찰/낙찰) 별도 컨텍스트로 둔다.
- 운영 컨텍스트의 `admin` 은 자체 애그리거트가 없다. 다른 컨텍스트의 서비스를 호출해 조회·조치하는 백오피스 도구다.

---

## 4. 컨텍스트 맵

### 4.1 관계 다이어그램

```
                          ┌──────────────────────┐
                          │   회원 (Generic)      │  Open Host Service
                          │   memberId 발급/검증  │  — 모든 컨텍스트의 상류
                          └───────────┬──────────┘
                                      │ (전 컨텍스트가 Conformist: memberId를 그대로 수용)
                                      ▼
                          ┌──────────────────────┐
                          │  카탈로그 (Supporting)│  post 등록 시 거래방식 결정
                          └───────┬──────────────┘
                          post 참조│
                       ┌──────────┴──────────┐
                       ▼                     ▼
              ┌─────────────────┐   ┌─────────────────┐
              │  나눔 (Core)     │   │  경매 (Core)     │
              │  신청자 선택      │   │  낙찰/즉시구매    │
              └────────┬────────┘   └────────┬────────┘
                       │  Customer-Supplier   │   거래 개시 → Trade 생성
                       └──────────┬───────────┘
                                  ▼
                       ┌────────────────────┐
                       │   거래 (Core)        │  상태 머신의 중심
                       └──┬──────┬──────┬────┘
              결제 정산 지시 │      │채팅방 │거래 완료
                          ▼      ▼생성   ▼
              ┌────────────┐ ┌───────┐ ┌────────────┐
              │ 결제 (Core) │ │채팅    │ │평판         │
              └─────┬──────┘ │(Supp.)│ │(Supporting) │
                    │        └───────┘ └────────────┘
        거래 완료 시 │ 결제 정산 + 거래/카탈로그/경매 반영 (§9 의도적 예외)
                    └───────────────────────────────▶

   ── 모든 Core·Supporting 컨텍스트 ──[도메인 이벤트]──▶ 알림 (순수 다운스트림)
```

### 4.2 관계 패턴

| 상류(Upstream) | 하류(Downstream) | 패턴 | 설명 |
| --- | --- | --- | --- |
| 회원 | 전 컨텍스트 | Open Host Service / Conformist | 모두 `memberId` 를 그대로 수용. 변환 없음 |
| 카탈로그 | 나눔, 경매 | Customer-Supplier | 게시글 등록 시 거래방식에 따라 나눔/경매 생성 |
| 나눔 | 거래 | Customer-Supplier | 신청자 선택 → 거래 컨텍스트에 Trade 생성 요청 |
| 경매 | 결제 | Customer-Supplier | 입찰·즉시구매 시 입찰가 결제(에스크로 보관) 생성, 상위 입찰 시 환불 |
| 경매 | 거래 | Customer-Supplier | 낙찰/즉시구매 → Trade 생성 요청 |
| 거래 | 결제, 카탈로그, 경매, 채팅, 평판 | Customer-Supplier | 거래 완료 시 결제 정산·게시글/경매 완료·온도를 일괄 반영 (§9) |
| 전 컨텍스트 | 알림 | Published Language | 도메인 이벤트가 곧 발행 언어. 알림은 이벤트만 구독 |

### 4.3 컨텍스트 간 통신 메커니즘

두 가지만 쓴다. 직접 다른 컨텍스트의 Mapper/테이블에 접근하는 것은 **금지**.

| 메커니즘 | 수단 | 언제 쓰는가 |
| --- | --- | --- |
| **동기 — 서비스 호출** | 상류 컨텍스트의 애플리케이션 서비스 인터페이스 호출 | 같은 비즈니스 트랜잭션에서 **즉시 일관성**이 필요할 때. 예: 신청자 선택 시 Trade 생성, 결제 성공 시 Trade/Post/Auction 갱신 |
| **비동기 — 도메인 이벤트** | Spring `ApplicationEventPublisher` + `@TransactionalEventListener(AFTER_COMMIT)` | **결과적 일관성**으로 충분한 부가 효과. 예: 알림 발송, WebSocket 푸시, 채팅 시스템 메시지 브로드캐스트 |

**판단 기준**: "이 후속 작업이 실패하면 거래가 잘못된 것인가?" → 그렇다면 동기(같은 트랜잭션). 아니라면 이벤트.
- 결제 성공인데 Trade가 COMPLETED 안 됨 → 금전 사고. → **동기**.
- 결제 성공인데 알림이 안 감 → 불편할 뿐. → **이벤트**.

---

## 5. 유비쿼터스 언어 용어집

코드·문서·대화·DB에서 **같은 개념은 같은 단어**로 부른다. 아래 표가 표준이다.

### 5.1 공통 용어

| 한국어 | 코드/DB 용어 | 정의 |
| --- | --- | --- |
| 게시글 | `post` | 나눔 또는 경매로 등록된 물품 글 |
| 거래방식 | `tradeType` (`DONATION`/`AUCTION`) | 게시글이 나눔인지 경매인지 |
| 나눔 | `DONATION` | 무상 양도. 결제 없음 |
| 경매 | `AUCTION` | 유상 거래. 입찰/즉시구매 후 결제 |
| 거래 | `trade` | 상대가 확정된 이후의 거래 1건. 나눔·경매 공통 |
| 거래 개시 | — | 신청자 선택·낙찰·즉시구매로 Trade가 생성되는 사건 |
| 온도 | `temperature` | 매너 평판 점수. 기본 36.5, 거래 완료 시 증가 |
| 감사 메시지 | `thanksMessage` | 거래 완료 후 상대에게 1회 작성하는 메시지 |

### 5.2 나눔 컨텍스트

| 한국어 | 코드 용어 | 정의 |
| --- | --- | --- |
| 나눔자 | provider (거래) / seller (채팅) | 나눔글 작성자. 물품을 주는 사람 |
| 신청 | `apply` | 나눔글에 받고 싶다고 의사 표시 |
| 신청자 / 후보 | `DonationCandidate` | 신청한 사람. 대기열의 한 항목 |
| 대기열 | WAITING 후보 목록 | 신청 순서대로 정렬된 후보들 |
| 신청자 선택 | `select` | 나눔자가 후보 1명을 SELECTED로 확정 |

### 5.3 경매 컨텍스트

| 한국어 | 코드 용어 | 정의 |
| --- | --- | --- |
| 판매자 | seller / provider | 경매글 작성자 |
| 입찰 | `Bid` / `placeBid` | 구매 의사 + 금액 제시 |
| 현재가 | `currentPrice` | 최고 WINNING 입찰가. 입찰 없으면 시작가 |
| 즉시구매 | `buyNow` | 즉시구매가로 경매를 즉시 종료하고 구매 확정 |
| 낙찰 | `WON` | 마감 시 최고 입찰자가 구매자로 확정됨 |
| 유찰 | `FAILED` | 입찰자 없이 마감됨 |
| 마감 | `close` | 마감 시간 도달. 스케줄러가 낙찰/유찰 처리 |

### 5.4 거래·결제 컨텍스트

| 한국어 | 코드 용어 | 정의 |
| --- | --- | --- |
| 제공자 | `providerId` | 물품을 주는 사람(나눔자/판매자) |
| 수령자 | `receiverId` | 물품을 받는 사람(선택된 신청자/구매자) |
| 결제 | `Payment` | **입찰 1건**에 대한 입찰가 결제. 입찰 단위로 생성된다 |
| 에스크로 보관 | `hold` / `HELD` | 입찰 성공 시 입찰가를 플랫폼이 보관하는 상태 |
| 환불 | `refund` / `REFUNDED` | 상위 입찰·거래 취소로 보관금을 입찰자에게 돌려주는 행위 |
| 정산 | `settle` / `SETTLED` | 거래 완료 시 보관금을 판매자에게 지급하는 행위 |
| 구매 확정 | `completeByBuyer` | **구매자**가 경매 거래를 완료시켜 정산을 트리거하는 행위 |

### 5.5 ⚠️ 컨텍스트 경계에서 이름이 바뀌는 용어 (함정)

같은 사람을 가리키지만 컨텍스트마다 다른 이름을 쓴다. 이건 버그가 아니라 **의도된 컨텍스트 번역**이다.

| 실제 인물 | 거래 컨텍스트 | 채팅 컨텍스트 | 비고 |
| --- | --- | --- | --- |
| 물품을 주는 사람 | `providerId` | `sellerId` | 나눔도 `sellerId` 로 매핑 (돈을 받지 않아도) |
| 물품을 받는 사람 | `receiverId` | `buyerId` | 나눔의 선택된 신청자도 `buyerId` |

> `trade.provider_id → chat_room.seller_id`, `trade.receiver_id → chat_room.buyer_id` 로 매핑한다.
> 채팅방 생성 시 이 변환을 명시적으로 수행한다.

---

## 6. 전술적 패턴 적용 원칙 (핵심 4개 컨텍스트 한정)

### 6.1 빌딩 블록 정의

| 블록 | 정의 | 이 프로젝트의 예 |
| --- | --- | --- |
| 애그리거트 | 일관성 경계를 공유하는 객체 묶음. 트랜잭션·동시성의 단위 | 경매(Auction+Bid), 나눔(DonationBoard+Candidate) |
| 애그리거트 루트 | 애그리거트의 유일한 진입점. 외부는 루트만 참조 | `Auction`, `DonationBoard`, `Trade`, `Payment` |
| 엔티티 | 식별자를 가지며 애그리거트 안에 속한 객체 | `Bid`, `DonationCandidate` |
| 값 객체(VO) | 식별자 없이 값으로 동등성을 따지는 불변 객체 | `Money`, `AuctionPeriod`, `Cancellation` |
| 도메인 이벤트 | "무언가 일어났다"는 과거 사실 | `BidPlaced`, `PaymentCompleted` |
| 리포지토리 | 애그리거트 단위 영속화 추상화 | `AuctionRepository` |

### 6.2 애그리거트 규칙

1. **외부는 루트를 통해서만** 애그리거트를 조작한다. 내부 엔티티(`Bid` 등)를 직접 변경 금지.
2. 다른 애그리거트는 **ID로만 참조**한다. 객체 참조 금지. (예: `Trade` 는 `Auction` 객체가 아니라 `auctionId` 만 보유)
3. 한 트랜잭션은 한 애그리거트만 수정한다. (예외 §9)
4. 불변식은 루트의 메서드 안에서 강제한다. 상태를 외부에서 set 하는 것 금지.
5. 애그리거트가 단독으로 알 수 없는 사실(예: 게시글 주인)은 **애플리케이션 서비스가 인자로 주입**한다. 규칙 자체는 여전히 도메인 메서드가 검증한다.

### 6.3 값 객체 규칙

- 불변(immutable). 생성자에서 유효성을 검증해 **항상 유효한 상태**만 존재하게 한다.
- `Money`: 원 단위 정수(`long`). 음수 불가. `plus`, `isGreaterThan`, `differenceFrom` 등 연산 메서드 보유.

### 6.4 리포지토리 규칙 — MyBatis와의 화해

전술적 DDD의 가장 큰 마찰점. 아래 규칙으로 MyBatis를 DDD 뒤에 숨긴다.

1. **리포지토리 인터페이스는 `domain/` 에** 둔다. 도메인은 영속성 기술(MyBatis)을 모른다.
2. **리포지토리 구현체와 MyBatis Mapper는 `infrastructure/` 에** 둔다. Mapper는 리포지토리 뒤에 숨는 구현 디테일이다.
3. **핵심 도메인의 애플리케이션 서비스는 Mapper를 직접 호출하지 않는다.** 오직 리포지토리만 쓴다.
4. 리포지토리는 **애그리거트 루트 단위로만** 입출력한다: `findByIdForUpdate(id) → 루트`, `save(루트)`.
5. **부분 영속화 허용**: 애그리거트가 큰 컬렉션(경매의 입찰 N건)을 가질 때, 전체를 메모리에 올리지 않고 변경분만 SQL로 반영해도 된다. 단 진입점은 항상 루트다.
   - 불변식은 컬렉션 전체를 들고 있어야 지켜지는 게 아니라, **루트의 연산이 항상 불변식을 유지하도록 작성**되고 `SELECT ... FOR UPDATE` 가 직렬성을 보장함으로써 지켜진다.
6. 동시성 락(`FOR UPDATE`)은 `Repository.findByIdForUpdate` 가 책임지며 Mapper XML에 명시한다.

### 6.5 Shared Kernel — `Money`

`Money` 값 객체는 경매·거래·결제 세 컨텍스트가 공유한다. 이는 의도된 **공유 커널(Shared Kernel)** 이다.
- 위치: `global/common/Money.java` (의존성 없는 순수 VO이므로 global 배치 허용)
- 규칙: Shared Kernel은 함부로 바꾸지 않는다. 변경 시 공유하는 세 컨텍스트 모두를 검토한다.

### 6.6 서비스 3종 구분

| 종류 | 위치 | 역할 |
| --- | --- | --- |
| 애플리케이션 서비스 | `application/` | 트랜잭션 경계, 리포지토리로 애그리거트 로드, 도메인 메서드 호출, 이벤트 발행, 컨텍스트 간 오케스트레이션. **비즈니스 규칙 없음** |
| 도메인 메서드 | 애그리거트 루트 안 | 비즈니스 규칙·불변식의 실제 구현 |
| 도메인 서비스 | `domain/` (필요 시) | 어느 한 애그리거트에도 속하지 않는 규칙. **MVP에서는 거의 불필요** — 대부분 오케스트레이션이라 애플리케이션 서비스가 담당 |

---

## 7. 핵심 애그리거트 설계

### 7.1 경매 (Auction Aggregate)

- **루트**: `Auction`
- **내부 엔티티**: `Bid` (입찰)
- **값 객체**: `Money`(start/current/buyNow price, bidPrice), `AuctionPeriod`(startAt, endAt)
- **외부 참조(ID)**: `postId`. 판매자 ID는 보유하지 않음 — 메서드 인자로 주입받음.

**불변식**
- `currentPrice` 는 항상 최고 WINNING 입찰가와 같다. (입찰 없으면 `startPrice`)
- WINNING 상태 `Bid` 는 동시에 최대 1건.
- 신규 입찰가 > `currentPrice`, 차액 ≥ `bidUnit`(기본 100), 100원 단위. (R10, R11)
- `status=OPEN` 且 `now < endAt` 일 때만 입찰·즉시구매 가능. (R13, R18)
- `winning_bid_id` 는 WINNING(진행 중) 또는 WON(마감 후) 입찰을 가리킨다.
- 즉시구매·낙찰 확정 시 최종 낙찰 입찰을 제외한 모든 입찰은 LOST. (R19)

**도메인 메서드 (시그니처 예시)**
```
Auction.open(postId, startPrice, buyNowPrice, period)   // 팩토리
placeBid(bidderId, amount, sellerId)   → BidPlaced, BidOutbid?   // R10~R12
buyNow(buyerId, sellerId)              → BuyNowConfirmed         // R13, R14, R19
close()                                → AuctionWon | AuctionFailed  // R15, R16
markInTrade() / markSold() / cancel()
```
- 판매자 본인 입찰 금지(R12)는 `sellerId` 인자로 검증. `sellerId == bidderId` → 거부.

**입찰·결제 연동(에스크로)**: 입찰가 결제(에스크로 보관)는 결제 컨텍스트의 책임이다. `AuctionService` 가
① 입찰 규칙 선검증 → ② 결제 컨텍스트로 PG 결제 → ③ 결제 성공 시 `Auction.placeBid` 로 입찰 확정 + 직전 WINNING 입찰자 결제 환불 순으로 오케스트레이션한다. `Auction` 애그리거트 자체는 금전을 직접 다루지 않는다. 트랜잭션 경계는 §9.2 예외 3 참조.

**동시성 경계**: 경매 1건. `SELECT auction FOR UPDATE` 로 입찰·즉시구매·마감을 직렬화.

**MyBatis 영속화 노트**: `AuctionRepository.findByIdForUpdate` 는 auction row를 FOR UPDATE로 잠그고, 입찰 처리에 필요한 최소 정보(직전 WINNING 입찰)만 함께 로드한다. 전체 입찰 목록은 로드하지 않는다(성능상 의도된 타협). `save` 는 변경분만 Mapper로 반영(직전 WINNING → OUTBID, 신규 Bid insert, auction 갱신).

### 7.2 나눔 (DonationBoard Aggregate)

- **루트**: `DonationBoard` — 한 나눔글의 신청 현황 전체
- **내부 엔티티**: `DonationCandidate` (신청자 후보)
- **값 객체**: 없음 (상태는 enum)
- **외부 참조(ID)**: `postId`

> `DonationBoard` 는 전용 테이블이 없다. `donation_candidate` 행들을 `post_id` 로 묶어 재구성하는 **모델 개념**이다. 모델과 테이블이 1:1일 필요는 없다.

**불변식**
- 한 회원은 한 나눔글에 후보 1건만. (R02, `uk_donation_candidate`)
- SELECTED 후보는 최대 1명. (R05)
- WAITING 후보만 SELECTED로 전이 가능.
- SELECTED 확정 시 나머지 WAITING은 모두 REJECTED. (F29)
- 나눔글 작성자는 후보가 될 수 없다. (R03) — `ownerId` 인자로 검증.

**도메인 메서드**
```
DonationBoard.of(postId, 기존 후보들)        // 재구성 팩토리
apply(memberId, ownerId)        → CandidateApplied    // R02, R03
select(candidateId)             → CandidateSelected   // R05, F29
cancelApplication(memberId)                            // WAITING → CANCELED
```

**동시성 경계**: 나눔글 1건의 후보 명단 전체. 신청자 선택 시 해당 post의 후보들을 `FOR UPDATE` 로 잠근다. 후보 수가 적으므로(수십 건) 전체 컬렉션을 로드해도 무방하다.

### 7.3 거래 (Trade Aggregate)

- **루트**: `Trade` (내부 엔티티 없음)
- **값 객체**: `Money`(finalPrice), `TradeParticipants`(providerId, receiverId — `provider≠receiver` 불변식), `Cancellation`(사유 enum + 상세)
- **외부 참조(ID)**: `postId`, `auctionId`(경매), `donationCandidateId`(나눔)

**불변식**
- `provider ≠ receiver`, `finalPrice ≥ 0`.
- `DONATION` 이면 `donationCandidateId` 만, `AUCTION` 이면 `auctionId` 만 (정확히 하나).
- 상태 전이: `CREATED→IN_TRADE→COMPLETED`, `IN_TRADE→CANCELED`.
- 거래 완료는 경매는 구매자(receiver), 나눔은 나눔자(provider)만 가능. — 호출자 ID를 인자로 검증.

**도메인 메서드**
```
Trade.forDonation(postId, candidateId, provider, receiver)   // 생성 시 IN_TRADE
Trade.forAuction(postId, auctionId, provider, receiver, finalPrice)
completeByDonation(callerId)   → TradeCompleted   // 나눔, caller==provider
completeByBuyer(callerId)      → TradeCompleted   // 경매, caller==receiver (구매자 구매 확정)
cancel(callerId, cancellation) → TradeCanceled    // caller ∈ {provider,receiver}
```
- 경매 거래 완료(`completeByBuyer`)는 결제 정산을 유발한다 — `TradeService` 가 같은 트랜잭션에서 `PaymentService.settle()` 을 호출한다(§9.2 예외 2).

**동시성 경계**: 거래 1건. 완료/취소 경합 방지를 위해 상태 전이 시 trade row `FOR UPDATE`.

### 7.4 결제 (Payment Aggregate)

- **루트**: `Payment` (내부 엔티티 없음)
- **값 객체**: `Money`(amount), `PgTransaction`(pgProvider, pgPaymentKey, pgOrderId, pgRefundKey), `RefundReason`
- **외부 참조(ID)**: `bidId`, `auctionId`, `tradeId`(낙찰 후 연결), `payerId`(입찰자), `payeeId`(판매자)

> 결제는 **입찰 1건마다 1건** 생성된다(`uk_payment_bid`). 거래 단위가 아니라 입찰 단위다.

**불변식**
- `amount > 0`, `amount == 입찰가`. (R20) — 입찰가를 인자로 검증.
- 한 입찰에 Payment는 1건. (`uk_payment_bid`)
- 상태 전이: `HELD→REFUNDED`, `HELD→SETTLED`. `HELD` 가 시작 상태(결제 성공 시점에 생성).
- `SETTLED`·`REFUNDED` 는 종료 상태. 한 번 도달하면 전이 불가.
- 거래당 `SETTLED` 는 1회. (R26) — 낙찰 입찰의 결제만 정산된다.

**도메인 메서드**
```
Payment.hold(bidId, auctionId, payerId, payeeId, amount, pgTransaction)  // 팩토리, HELD
linkTrade(tradeId)                          // 낙찰 시 거래 연결
refund(reason)            → PaymentRefunded  // HELD → REFUNDED (R22, R25)
settle()                  → PaymentSettled   // HELD → SETTLED  (R24)
```
- `hold` 는 PG 승인이 성공한 뒤에만 호출된다. 승인 실패 시 Payment 인스턴스 자체가 만들어지지 않는다.
- `refund` 사유: 상위 입찰(`OUTBID`), 거래 취소(`TRADE_CANCELED`), 입찰 무효(`BID_REJECTED`).

**동시성 경계**: 결제 1건. 환불·정산 경합 방지를 위해 `findByBidIdForUpdate` 로 직렬화.

---

## 8. 도메인 이벤트 카탈로그

도메인 이벤트는 **결과적 일관성으로 충분한 부가 효과**에만 쓴다. 핸들러는 `@TransactionalEventListener(AFTER_COMMIT)`.

| 이벤트 | 발행 컨텍스트 | 발생 시점 | AFTER_COMMIT 후속 처리 |
| --- | --- | --- | --- |
| `CandidateApplied` | 나눔 | 나눔 신청 | (없음) |
| `CandidateSelected` | 나눔 | 신청자 선택 | 알림 `DONATION_SELECTED`, 채팅 시스템 메시지 |
| `BidPlaced` | 경매 | 입찰 성공(결제 보관 포함) | WebSocket `/topic/auction/{id}` 현재가 브로드캐스트 |
| `BidOutbid` | 경매 | 기존 최고가가 밀림 | 알림 `BID_OUTBID`, 직전 입찰자 결제 환불 |
| `BuyNowConfirmed` | 경매 | 즉시구매 확정 | 알림 `BUY_NOW_CONFIRMED`, WebSocket 종료 알림 |
| `AuctionWon` | 경매 | 마감 시 낙찰 확정 | 알림 `AUCTION_WON` |
| `AuctionFailed` | 경매 | 마감 시 유찰 | (선택) 판매자 알림 |
| `TradeCompleted` | 거래 | 거래 완료 | 알림 `PAYMENT_COMPLETED`(구매자), 채팅방 COMPLETED + 시스템 메시지 |
| `TradeCanceled` | 거래 | 거래 취소 | 알림 `TRADE_CANCELED`, 채팅방 CANCELED + 시스템 메시지 |
| `PaymentRefunded` | 결제 | 입찰금 환불(상위 입찰/거래 취소) | (선택) 입찰자 알림 — `BidOutbid` 알림과 겹치면 생략 |
| `PaymentSettled` | 결제 | 거래 완료로 판매자 정산 | 알림 `SETTLEMENT_COMPLETED`(판매자), 채팅 시스템 메시지 |

**발행 규약**
- 애그리거트 루트의 메서드는 발생 사실을 `registerEvent(...)` 로 자신에게 기록한다.
- 애플리케이션 서비스가 `save()` 후 루트에 모인 이벤트를 꺼내 `ApplicationEventPublisher` 로 발행한다.
- 이벤트 이름은 **과거형**(`BidPlaced`, `PlaceBid` 아님).

---

## 9. 트랜잭션 경계와 일관성 정책

### 9.1 원칙

**한 트랜잭션은 한 애그리거트만 수정한다.** 애그리거트 간 일관성은 도메인 이벤트로 결과적 일관성을 달성한다.

### 9.2 의도적 예외 — 단일 트랜잭션 cross-aggregate 처리

아래 3개 흐름은 원칙을 의도적으로 위반한다. **금전·거래 정합성이 결과적 일관성으로는 위험하기 때문**이다.

**예외 1 — 신청자 선택** (`DonationService.select`)
- 한 트랜잭션 안: `DonationBoard` 전이 + `Trade` 생성 + `ChatRoom` 생성.
- 이유: 후보는 SELECTED인데 Trade가 없으면 거래를 진행할 수 없는 깨진 상태가 된다.

**예외 2 — 거래 완료(정산)** (`TradeService.complete`)
- 한 트랜잭션 안: `Trade`=COMPLETED + `Payment`=SETTLED(판매자 정산) + `Post`=COMPLETED + `Auction`=SOLD + 온도 이력.
- 이유: 거래는 완료됐는데 정산이 누락되거나, 정산은 됐는데 거래/게시글 상태가 어긋나면 곧바로 금전 사고·분쟁이다. (R24)
- 판매자 송금 PG 외부 호출 자체의 결과 처리는 트랜잭션과 분리해 재시도로 보강한다.

**예외 3 — 입찰 + 결제** (`AuctionService.placeBid` / `buyNow`)
- 한 트랜잭션 안: 신규 `Payment`=HELD 생성 + `Auction.placeBid`(신규 WINNING) + 직전 WINNING 입찰 OUTBID 전이.
- 이유: 입찰은 성립했는데 결제가 없거나, 결제는 됐는데 입찰이 없으면 곧바로 금전 사고다.
- 직전 입찰자에 대한 PG 환불은 외부 호출이므로 같은 트랜잭션에 묶지 않고 AFTER_COMMIT 으로 처리하되, 실패 시 재시도한다.

**트레이드오프 수용**: 위 3개 흐름은 여러 컨텍스트가 한 트랜잭션에 묶인다. 이는 결합도 비용을 알면서도 **정합성을 위해 수용한 결정**이다. 그 외 모든 cross-aggregate 영향(알림·푸시·평판 일부, PG 환불/송금 외부 호출)은 도메인 이벤트 또는 후속 처리로 분리한다.

> 구현 시: 이 흐름들의 애플리케이션 서비스는 다른 컨텍스트의 **애플리케이션 서비스를 동기 호출**한다(Mapper 직접 접근 아님). 예: `TradeService.complete()` → `PaymentService.settle()` → `PostService.markCompleted()` → `AuctionService.markSold()`.

### 9.3 동시성 락 요약

| 흐름 | 락 대상 | 비고 |
| --- | --- | --- |
| 입찰 / 즉시구매 / 마감 | `auction` row `FOR UPDATE` | 경매 애그리거트 = 동시성 단위. 입찰 결제(HELD)도 같은 트랜잭션 |
| 신청자 선택 | 해당 post의 `donation_candidate` 후보군 `FOR UPDATE` | 나눔 애그리거트 = 동시성 단위 |
| 환불 / 정산 | `payment` row `FOR UPDATE` | 결제 애그리거트 = 동시성 단위 |
| 거래 완료 / 취소 | `trade` row `FOR UPDATE` | 거래 애그리거트 = 동시성 단위. 완료 시 결제 정산을 함께 처리 |

> 애그리거트 경계 = 트랜잭션 경계 = 동시성 경계. 세 가지가 일치한다.

---

## 10. 단순 도메인 처리 방침 (Supporting / Generic)

핵심 4개 컨텍스트를 제외한 나머지(회원·카탈로그·채팅·평판·알림·운영)는 **기존 계층형 구조를 그대로 유지**한다.

- `Controller → Service → Mapper → Domain(POJO)` 구조.
- Domain은 POJO + Lombok. 단순 상태 변경 메서드(`markCompleted()` 등)는 둬도 좋지만 애그리거트·리포지토리 추상화는 강제하지 않는다.
- 비즈니스 규칙 검증은 Service에서 한다.
- 리포지토리 인터페이스 분리 없이 MyBatis Mapper를 Service가 직접 쓴다.

**이유**: 이들은 불변식이 빈약하고 대부분 CRUD다. 리치 모델로 만들어도 얻는 안전성보다 보일러플레이트 비용이 크다.

> 단, 컨텍스트 경계 규칙(§4.3)은 단순 도메인에도 동일 적용된다 — 다른 컨텍스트의 Mapper/테이블 직접 접근 금지.

---

## 11. 패키지 구조

### 11.1 핵심 도메인 (경매·나눔·거래·결제)

```
auction/
├── controller/          AuctionController, BidController
├── application/         AuctionService, AuctionCloseScheduler   ← 애플리케이션 서비스
├── domain/
│   ├── Auction.java             애그리거트 루트
│   ├── Bid.java                 엔티티
│   ├── AuctionPeriod.java       값 객체
│   ├── AuctionRepository.java   리포지토리 인터페이스
│   └── event/                   BidPlaced, BidOutbid, BuyNowConfirmed ...
├── infrastructure/
│   ├── AuctionRepositoryImpl.java   리포지토리 구현
│   ├── AuctionMapper.java           MyBatis 매퍼 인터페이스
│   └── BidMapper.java
└── dto/
```

> 매퍼 XML은 종전대로 `src/main/resources/mapper/` 에 둔다.

### 11.2 단순 도메인 (회원·카탈로그·채팅·평판·알림·운영)

```
member/
├── controller/
├── service/             기존 계층형 서비스
├── repository/          MemberMapper (MyBatis)
├── domain/              Member.java (POJO)
└── dto/
```

> 패키지 레이아웃만 봐도 그 도메인이 DDD 방식인지 계층형인지 구분된다.
> `application/`+`infrastructure/` 가 있으면 핵심 도메인, `service/`+`repository/` 면 단순 도메인.

---

## 12. 구현 전 체크리스트

핵심 도메인 코드를 작성하기 전 자가 점검:

```
[ ] 1. 비즈니스 규칙(R##)을 애플리케이션 서비스가 아니라 애그리거트 루트 메서드에서 검증하는가?
[ ] 2. 애그리거트 외부에서 내부 엔티티를 직접 변경하지 않는가? (루트 경유)
[ ] 3. 다른 애그리거트를 객체가 아닌 ID로 참조하는가?
[ ] 4. 애플리케이션 서비스가 다른 컨텍스트의 Mapper를 직접 호출하지 않는가? (서비스 호출 또는 이벤트)
[ ] 5. 리포지토리 인터페이스가 domain/, 구현·Mapper가 infrastructure/ 에 있는가?
[ ] 6. 한 트랜잭션이 한 애그리거트만 수정하는가? (§9 예외 제외)
[ ] 7. 도메인 이벤트 이름이 과거형인가?
[ ] 8. 부가 효과(알림/푸시)가 AFTER_COMMIT 리스너로 분리됐는가?
```
