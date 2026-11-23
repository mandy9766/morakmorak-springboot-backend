# ERD 설계서 (최종본)

| 항목 | 내용 |
| --- | --- |
| 서비스명 | 모락 (募樂 — 나눔·경매 기반 중고거래 플랫폼) |
| 문서 버전 | 최종본 (as-built) |
| 작성 기준일 | 2026-06-24 |
| 기준 스키마 | Flyway 마이그레이션 **V1 ~ V13** 적용 후 실제 스키마 |
| 직전 문서 | `docs/ERD_수정본.md` (V1 초기 스키마 기준) |

> 본 문서는 `ERD_수정본.md` 이후 **충전형 포인트 지갑 전환(Sprint W)** 및 후속 마이그레이션(V5~V13)을 모두 반영한 **최종 실제 스키마**다.
> 각 테이블 DDL은 `CREATE` + 이후 `ALTER`를 병합한 **현재 형상**으로 기술한다.

---

## 0. 테이블 목록 & 구현 상태

| # | 테이블 | 도메인 | 최초/변경 | 구현 상태 |
| --- | --- | --- | --- | --- |
| 1 | `member` | 회원 | V1, **V8**(빌링키) | ✅ |
| 2 | `post` | 게시글 | V1 | ✅ |
| 3 | `post_image` | 게시글 | V1 | ✅ |
| 4 | `post_favorite` | 찜 | V1 | ✅ |
| 5 | `donation_candidate` | 나눔 | V1, **V11**(신청 메시지) | ✅ |
| 6 | `auction` | 경매 | V1 | ✅ |
| 7 | `bid` | 경매 | V1 | ✅ |
| 8 | `trade` | 거래 | V1 | ✅ |
| 9 | `chat_room` | 채팅 | V1, **V13**(last_message_id) | ✅ |
| 10 | `chat_room_read` | 채팅 | V1 | ✅ |
| 11 | `message` | 채팅 | V1 | ✅ |
| 12 | `payment` | 결제(상태 기록) | V1 | ✅ |
| 13 | **`wallet`** | 지갑 | **V5** | ✅ 신규 |
| 14 | **`point_ledger`** | 지갑 | **V6** | ✅ 신규 |
| 15 | **`wallet_charge`** | 지갑 | **V7, V8** | ✅ 신규 |
| 16 | `temperature_history` | 온도 | V1 | ✅ |
| 17 | `thanks_message` | 감사 | V1 | ✅ |
| 18 | `notification` | 알림 | V1, **V9·V12**(타입 확장) | 🟡 부분 |
| 19 | `report` | 신고 | V1 | ⚠️ 스키마만 존재(미구현) |
| 20 | `notice` | 공지 | V1 | ⚠️ 스키마만 존재(미구현) |
| 21 | `shedlock` | 인프라 | **V3** | ✅ 스케줄러 락 |

> **범례**: ✅ 구현 완료 · 🟡 부분 구현 · ⚠️ 테이블은 생성되었으나 애플리케이션 기능 미구현
>
> ⚠️ **참고**: 채팅 내 카카오맵 거래장소 지정 기능은 통합 브랜치에 존재하나, **현재 검토 브랜치 스키마(V1~V13)에는 관련 컬럼이 없다.** 해당 기능 병합 시 별도 마이그레이션(예: `chat_room` 또는 `trade`에 거래장소 좌표/주소 컬럼)이 추가되어야 한다.

---

## 1. 회원 / 인증

### Member

```sql
CREATE TABLE member (
    member_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    nickname VARCHAR(50) NOT NULL UNIQUE,
    profile_image_url VARCHAR(500),
    temperature DECIMAL(4,1) NOT NULL DEFAULT 36.5,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    payment_customer_key VARCHAR(50),          -- [V8] Toss 빌링 customerKey (지갑 충전용)

    last_login_at DATETIME,
    withdrawn_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_member_role
        CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT chk_member_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'WITHDRAWN')),

    UNIQUE KEY uk_member_payment_customer_key (payment_customer_key)   -- [V8]
);
```

> [V8] `payment_customer_key` + 유니크 인덱스 추가 — 지갑 충전(Toss) 시 회원별 결제 고객키 매핑.
> `SUSPENDED` 상태는 스키마상 유효하나 관리자 정지 기능 미구현으로 실사용되지 않음.

---

## 2. 게시글 / 이미지 / 찜

### Post

```sql
CREATE TABLE post (
    post_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,

    title VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,

    trade_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',

    category VARCHAR(50) NOT NULL DEFAULT '기타',
    location VARCHAR(100),

    thumbnail_image_url VARCHAR(500),

    view_count INT NOT NULL DEFAULT 0,
    favorite_count INT NOT NULL DEFAULT 0,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_post_trade_type
        CHECK (trade_type IN ('DONATION', 'AUCTION')),
    CONSTRAINT chk_post_status
        CHECK (status IN ('OPEN', 'RESERVED', 'IN_TRADE', 'COMPLETED', 'CANCELED', 'HIDDEN', 'DELETED')),
    CONSTRAINT fk_post_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),

    INDEX idx_post_status_created (status, created_at),
    INDEX idx_post_member_created (member_id, created_at)   -- [V4] 내 게시글 목록 조회
);
```

### Post Image

```sql
CREATE TABLE post_image (
    image_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,

    image_url VARCHAR(500) NOT NULL,
    original_file_name VARCHAR(255),
    stored_file_name VARCHAR(255),

    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_post_image_post
        FOREIGN KEY (post_id) REFERENCES post(post_id),

    INDEX idx_post_image_post_sort (post_id, sort_order)
);
```

### Post Favorite

```sql
CREATE TABLE post_favorite (
    favorite_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_post_favorite_post
        FOREIGN KEY (post_id) REFERENCES post(post_id),
    CONSTRAINT fk_post_favorite_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT uk_post_favorite
        UNIQUE (post_id, member_id),

    INDEX idx_post_favorite_member_created (member_id, created_at)
);
```

> `post.favorite_count`는 애플리케이션 레벨에서 찜 추가/취소 시 동기화한다.

---

## 3. 나눔

### Donation Candidate

```sql
CREATE TABLE donation_candidate (
    candidate_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,

    message VARCHAR(300) NULL,                 -- [V11] 나눔 신청 시 메시지

    status VARCHAR(20) NOT NULL DEFAULT 'WAITING',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    selected_at DATETIME,
    canceled_at DATETIME,

    CONSTRAINT chk_donation_candidate_status
        CHECK (status IN ('WAITING', 'SELECTED', 'REJECTED', 'CANCELED')),
    CONSTRAINT fk_donation_candidate_post
        FOREIGN KEY (post_id) REFERENCES post(post_id),
    CONSTRAINT fk_donation_candidate_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT uk_donation_candidate
        UNIQUE (post_id, member_id)
);
```

> [V11] `message` 컬럼 추가 — 나눔 신청자가 신청 시 남기는 한 줄 메시지.

---

## 4. 경매 / 입찰

### Auction

```sql
CREATE TABLE auction (
    auction_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL UNIQUE,

    start_price BIGINT NOT NULL,
    current_price BIGINT NOT NULL,
    buy_now_price BIGINT,

    bid_unit BIGINT NOT NULL DEFAULT 100,

    start_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    end_at DATETIME NOT NULL,
    closed_at DATETIME,

    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    winning_bid_id BIGINT,
    bid_count INT NOT NULL DEFAULT 0,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_auction_status
        CHECK (status IN ('OPEN', 'RESERVED', 'IN_TRADE', 'SOLD', 'FAILED', 'CANCELED')),
    CONSTRAINT fk_auction_post
        FOREIGN KEY (post_id) REFERENCES post(post_id),

    INDEX idx_auction_status_end_at (status, end_at)
);

-- 순환 참조 회피: auction·bid 생성 후 추가
ALTER TABLE auction
    ADD CONSTRAINT fk_auction_winning_bid
    FOREIGN KEY (winning_bid_id) REFERENCES bid(bid_id);
```

> 낙찰자는 `winning_bid_id → bid` JOIN으로 조회 (`winner_id` 컬럼 없음).
> 마감 처리는 1분 주기 스케줄러가 경매별 독립 트랜잭션으로 병렬 수행(ShedLock).

### Bid

```sql
CREATE TABLE bid (
    bid_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    auction_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,

    bid_price BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'WINNING',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_bid_status
        CHECK (status IN ('WINNING', 'OUTBID', 'WON', 'LOST', 'CANCELED')),
    CONSTRAINT fk_bid_auction
        FOREIGN KEY (auction_id) REFERENCES auction(auction_id),
    CONSTRAINT fk_bid_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),

    INDEX idx_bid_auction_created (auction_id, created_at),
    INDEX idx_bid_auction_price (auction_id, bid_price DESC),
    INDEX idx_bid_member_created (member_id, created_at)   -- [V4] 내 입찰 목록 조회
);
```

> 입찰 1건마다 보관(hold)이 발생하며, `payment` 1건이 상태(`HELD`)로 기록된다.
> 실제 잔액 보관/환불/정산은 **`wallet` 도메인**이 담당한다(§7).

---

## 5. 거래

### Trade

```sql
CREATE TABLE trade (
    trade_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,

    auction_id BIGINT,
    donation_candidate_id BIGINT,

    provider_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,

    trade_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'CREATED',

    final_price BIGINT NOT NULL DEFAULT 0,

    canceled_reason VARCHAR(50),
    canceled_detail TEXT,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    completed_at DATETIME,
    canceled_at DATETIME,

    CONSTRAINT fk_trade_post FOREIGN KEY (post_id) REFERENCES post(post_id),
    CONSTRAINT fk_trade_auction FOREIGN KEY (auction_id) REFERENCES auction(auction_id),
    CONSTRAINT fk_trade_donation_candidate FOREIGN KEY (donation_candidate_id) REFERENCES donation_candidate(candidate_id),
    CONSTRAINT fk_trade_provider FOREIGN KEY (provider_id) REFERENCES member(member_id),
    CONSTRAINT fk_trade_receiver FOREIGN KEY (receiver_id) REFERENCES member(member_id),

    CONSTRAINT uk_trade_auction UNIQUE (auction_id),
    CONSTRAINT uk_trade_donation_candidate UNIQUE (donation_candidate_id),

    CONSTRAINT chk_trade_different_members CHECK (provider_id <> receiver_id),
    CONSTRAINT chk_trade_type CHECK (trade_type IN ('DONATION', 'AUCTION')),
    CONSTRAINT chk_trade_status CHECK (status IN ('CREATED', 'IN_TRADE', 'COMPLETED', 'CANCELED')),
    CONSTRAINT chk_trade_final_price CHECK (final_price >= 0),
    CONSTRAINT chk_trade_reference_by_type CHECK (
        (trade_type = 'DONATION' AND donation_candidate_id IS NOT NULL AND auction_id IS NULL)
        OR
        (trade_type = 'AUCTION' AND auction_id IS NOT NULL AND donation_candidate_id IS NULL)
    ),

    INDEX idx_trade_provider_status (provider_id, status),
    INDEX idx_trade_receiver_status (receiver_id, status),
    INDEX idx_trade_post_status (post_id, status)
);
```

> `provider_id`=나눔자/판매자, `receiver_id`=받는 사람/구매자.
> 경매 거래 완료 시 `final_price`만큼 구매자 지갑 보관금 → 판매자 지갑으로 정산(§7).

---

## 6. 채팅

### Chat Room

```sql
CREATE TABLE chat_room (
    chat_room_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trade_id BIGINT NOT NULL,

    seller_id BIGINT NOT NULL,
    buyer_id BIGINT NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    last_message_content VARCHAR(500),
    last_message_at DATETIME,
    last_message_id BIGINT,                    -- [V13] 마지막 메시지 ID

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_chat_room_status
        CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELED', 'BLOCKED')),
    CONSTRAINT fk_chat_room_trade FOREIGN KEY (trade_id) REFERENCES trade(trade_id),
    CONSTRAINT fk_chat_room_seller FOREIGN KEY (seller_id) REFERENCES member(member_id),
    CONSTRAINT fk_chat_room_buyer FOREIGN KEY (buyer_id) REFERENCES member(member_id),
    CONSTRAINT uk_chat_room_trade UNIQUE (trade_id),
    CONSTRAINT chk_chat_room_different_members CHECK (seller_id <> buyer_id),

    INDEX idx_chat_room_seller_last_message (seller_id, last_message_at),
    INDEX idx_chat_room_buyer_last_message (buyer_id, last_message_at),
    INDEX idx_chat_room_last_message_id (last_message_id)   -- [V13]
);
```

> [V13] `last_message_id` 추가 — 마지막 메시지 식별/정렬 보강.
> 나눔도 나눔자=`seller_id`, 받는 사람=`buyer_id`로 매핑.

### Chat Room Read

```sql
CREATE TABLE chat_room_read (
    chat_room_read_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_room_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,

    last_read_message_id BIGINT,
    last_read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_chat_room_read_chat_room FOREIGN KEY (chat_room_id) REFERENCES chat_room(chat_room_id),
    CONSTRAINT fk_chat_room_read_member FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT uk_chat_room_read UNIQUE (chat_room_id, member_id)
);
```

> 안 읽은 메시지 수 = `message_id > last_read_message_id` 조건으로 계산.

### Message

```sql
CREATE TABLE message (
    message_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_room_id BIGINT NOT NULL,
    sender_id BIGINT,

    content TEXT NOT NULL,
    message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',

    deleted_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_message_chat_room FOREIGN KEY (chat_room_id) REFERENCES chat_room(chat_room_id),
    CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES member(member_id),
    CONSTRAINT chk_message_type CHECK (message_type IN ('TEXT', 'IMAGE', 'SYSTEM')),
    CONSTRAINT chk_message_sender CHECK (
        (message_type = 'SYSTEM' AND sender_id IS NULL)
        OR (message_type <> 'SYSTEM' AND sender_id IS NOT NULL)
    ),

    INDEX idx_message_chat_room_created_id (chat_room_id, created_at, message_id)
);
```

> 시스템 메시지: `sender_id = NULL` + `message_type = 'SYSTEM'` (DB CHECK 동시 강제).

---

## 7. 결제 / 충전형 포인트 지갑 (Sprint W 전환)

> **모델 변경 (수정본 → 최종본)**: 입찰마다 PG로 직접 결제하던 방식 → **미리 충전한 포인트 잔액**을 보관(hold)/정산(settle)/환불(release)하는 방식.
> - 실제 잔액 이동: **`wallet`** (available/held) + **`point_ledger`** (원장)
> - PG(Toss) 외부 결제: **`wallet_charge`** (지갑 충전 경로에서만 사용)
> - **`payment`**: 입찰(bid)별 결제 **상태 기록**(HELD/SETTLED/REFUNDED) 담당. 금액의 실제 이동은 wallet이 수행.

### Payment (상태 기록)

```sql
CREATE TABLE payment (
    payment_id BIGINT AUTO_INCREMENT PRIMARY KEY,

    bid_id BIGINT NOT NULL,
    auction_id BIGINT NOT NULL,
    trade_id BIGINT,

    payer_id BIGINT NOT NULL,
    payee_id BIGINT NOT NULL,

    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'HELD',

    pg_provider VARCHAR(50),
    pg_payment_key VARCHAR(255),
    pg_order_id VARCHAR(255),
    pg_refund_key VARCHAR(255),
    refund_reason VARCHAR(50),

    held_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    refunded_at DATETIME,
    settled_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_payment_bid FOREIGN KEY (bid_id) REFERENCES bid(bid_id),
    CONSTRAINT fk_payment_auction FOREIGN KEY (auction_id) REFERENCES auction(auction_id),
    CONSTRAINT fk_payment_trade FOREIGN KEY (trade_id) REFERENCES trade(trade_id),
    CONSTRAINT fk_payment_payer FOREIGN KEY (payer_id) REFERENCES member(member_id),
    CONSTRAINT fk_payment_payee FOREIGN KEY (payee_id) REFERENCES member(member_id),

    CONSTRAINT uk_payment_bid UNIQUE (bid_id),
    CONSTRAINT uk_payment_trade UNIQUE (trade_id),
    CONSTRAINT chk_payment_status CHECK (status IN ('HELD', 'REFUNDED', 'SETTLED')),
    CONSTRAINT chk_payment_amount CHECK (amount > 0),

    INDEX idx_payment_auction_status (auction_id, status),
    INDEX idx_payment_payer_status (payer_id, status),
    INDEX idx_payment_status_created (status, created_at)
);
```

> `uk_payment_bid`: 입찰 1건당 결제 1건. `refund_reason`: `OUTBID`/`TRADE_CANCELED`/`BID_REJECTED`.

### Wallet [V5]

```sql
CREATE TABLE wallet (
    member_id BIGINT NOT NULL PRIMARY KEY,
    available BIGINT NOT NULL DEFAULT 0,        -- 사용 가능 잔액
    held BIGINT NOT NULL DEFAULT 0,             -- 입찰 보관(hold) 중 금액
    version BIGINT NOT NULL DEFAULT 0,          -- 낙관적 락 버전
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT ck_wallet_nonneg
        CHECK (available >= 0 AND held >= 0)
);
```

> 회원 1명당 지갑 1개(member_id = PK). 정산 시 다중 지갑 락은 **member_id 오름차순 고정**으로 데드락 방지.

### Point Ledger [V6]

```sql
CREATE TABLE point_ledger (
    ledger_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    ref_key VARCHAR(100),                       -- 멱등 키 / 참조 키
    ref_type VARCHAR(20),
    ref_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ledger_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT ck_ledger_type
        CHECK (type IN ('DEPOSIT', 'HOLD', 'RELEASE', 'SETTLE', 'BUYNOW')),

    INDEX idx_ledger_member_created (member_id, created_at)
);
```

> 잔액 이동 원장. `DEPOSIT`(충전)/`HOLD`(입찰 보관)/`RELEASE`(환불)/`SETTLE`(정산)/`BUYNOW`(즉시구매).

### Wallet Charge [V7, V8]

```sql
CREATE TABLE wallet_charge (
    charge_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'READY',

    pg_provider VARCHAR(50) NOT NULL,
    pg_order_id VARCHAR(255) NOT NULL,
    pg_payment_key VARCHAR(255),

    customer_key VARCHAR(50) NOT NULL,          -- [V8] 회원 결제 고객키
    idempotency_key VARCHAR(100),               -- [V8] 멱등 키

    failure_code VARCHAR(100),
    failure_message VARCHAR(255),

    requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at DATETIME,
    failed_at DATETIME,
    canceled_at DATETIME,
    refunded_at DATETIME,
    last_checked_at DATETIME,                   -- [V8] 상태 재조회 시각
    unknown_at DATETIME,                        -- [V8] UNKNOWN 진입 시각
    expired_at DATETIME,                        -- [V8] 만료 시각

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet_charge_member
        FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT uk_wallet_charge_order UNIQUE (pg_order_id),
    CONSTRAINT uk_wallet_charge_payment UNIQUE (pg_payment_key),
    CONSTRAINT ck_wallet_charge_status
        CHECK (status IN ('READY', 'CONFIRMING', 'APPROVED', 'FAILED', 'UNKNOWN', 'EXPIRED', 'CANCELED', 'REFUNDED')),  -- [V8 확장]
    CONSTRAINT ck_wallet_charge_amount CHECK (amount > 0),

    INDEX idx_wallet_charge_member_created (member_id, created_at),
    INDEX idx_wallet_charge_status_created (status, created_at),
    INDEX idx_wallet_charge_recoverable (status, updated_at)   -- [V8] 미결 충전 복구 스캔
);
```

> [V8] 충전 신뢰성 강화: `customer_key`(NOT NULL), `idempotency_key`, 상태 추적 컬럼(`last_checked_at`/`unknown_at`/`expired_at`), 상태값 확장(`CONFIRMING`/`UNKNOWN`/`EXPIRED`), 복구 스캔 인덱스.
> PG 외부 호출 실패 시 `PaymentRefundRetryScheduler` 등으로 재시도.

---

## 8. 온도 / 감사 메시지

### Temperature History

```sql
CREATE TABLE temperature_history (
    temperature_history_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    trade_id BIGINT NOT NULL,

    change_value DECIMAL(4,1) NOT NULL,
    reason VARCHAR(50) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_temperature_history_member FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT fk_temperature_history_trade FOREIGN KEY (trade_id) REFERENCES trade(trade_id),
    CONSTRAINT chk_temperature_change_value CHECK (change_value <> 0),

    INDEX idx_temperature_history_member_created (member_id, created_at)
);
```

### Thanks Message

```sql
CREATE TABLE thanks_message (
    thanks_message_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trade_id BIGINT NOT NULL,

    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_thanks_message_trade FOREIGN KEY (trade_id) REFERENCES trade(trade_id),
    CONSTRAINT fk_thanks_message_sender FOREIGN KEY (sender_id) REFERENCES member(member_id),
    CONSTRAINT fk_thanks_message_receiver FOREIGN KEY (receiver_id) REFERENCES member(member_id),
    CONSTRAINT uk_thanks_message_trade_sender UNIQUE (trade_id, sender_id),
    CONSTRAINT chk_thanks_message_different_members CHECK (sender_id <> receiver_id),

    INDEX idx_thanks_message_receiver_created (receiver_id, created_at)
);
```

---

## 9. 알림

### Notification [V1 + V9·V12 타입 확장]

```sql
CREATE TABLE notification (
    notification_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,

    type VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    content VARCHAR(500),

    target_post_id BIGINT,
    target_trade_id BIGINT,
    target_chat_room_id BIGINT,
    target_url VARCHAR(500),

    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_notification_member FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT fk_notification_target_post FOREIGN KEY (target_post_id) REFERENCES post(post_id),
    CONSTRAINT fk_notification_target_trade FOREIGN KEY (target_trade_id) REFERENCES trade(trade_id),
    CONSTRAINT fk_notification_target_chat_room FOREIGN KEY (target_chat_room_id) REFERENCES chat_room(chat_room_id),

    -- [V12] 최종 타입 집합
    CONSTRAINT chk_notification_type CHECK (type IN (
        'DONATION_SELECTED',
        'DONATION_APPLIED',          -- [V12]
        'BID_PLACED',                -- [V12]
        'BID_OUTBID',
        'AUCTION_WON',
        'BUY_NOW_CONFIRMED',
        'PAYMENT_COMPLETED',
        'SETTLEMENT_COMPLETED',
        'TRADE_CANCELED',
        'THANKS_MESSAGE_RECEIVED',   -- [V12]
        'CHAT_NEW_MESSAGE',
        'REPORT_PROCESSED',
        'AUCTION_EXTENDED'           -- [V9]
    )),

    INDEX idx_notification_member_created (member_id, created_at DESC),
    INDEX idx_notification_member_unread (member_id, is_read, created_at DESC)
);
```

> 타입 확장 이력: [V9] `AUCTION_EXTENDED` → [V12] `DONATION_APPLIED`·`BID_PLACED`·`THANKS_MESSAGE_RECEIVED` 추가.
> `REPORT_PROCESSED`는 신고 미구현으로 실발송되지 않음.

---

## 10. 미구현 도메인 (스키마만 존재)

> 아래 두 테이블은 V1에서 생성되었으나 애플리케이션 기능(신고·공지)이 미구현이다. 스키마 참고용으로만 유지한다.

### Report

```sql
CREATE TABLE report (
    report_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reporter_id BIGINT NOT NULL,

    target_member_id BIGINT,
    target_post_id BIGINT,
    target_chat_room_id BIGINT,
    target_message_id BIGINT,

    reason VARCHAR(50) NOT NULL,
    content TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    processed_by BIGINT,
    processed_at DATETIME,
    process_memo TEXT,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES member(member_id),
    CONSTRAINT fk_report_target_member FOREIGN KEY (target_member_id) REFERENCES member(member_id),
    CONSTRAINT fk_report_target_post FOREIGN KEY (target_post_id) REFERENCES post(post_id),
    CONSTRAINT fk_report_target_chat_room FOREIGN KEY (target_chat_room_id) REFERENCES chat_room(chat_room_id),
    CONSTRAINT fk_report_target_message FOREIGN KEY (target_message_id) REFERENCES message(message_id),
    CONSTRAINT fk_report_processed_by FOREIGN KEY (processed_by) REFERENCES member(member_id),
    CONSTRAINT chk_report_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT chk_report_target_exactly_one CHECK (
        (CASE WHEN target_member_id IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN target_post_id IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN target_chat_room_id IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN target_message_id IS NOT NULL THEN 1 ELSE 0 END) = 1
    ),

    INDEX idx_report_status_created (status, created_at),
    INDEX idx_report_reporter_created (reporter_id, created_at)
);
```

### Notice

```sql
CREATE TABLE notice (
    notice_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    admin_id BIGINT NOT NULL,

    title VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,

    CONSTRAINT fk_notice_admin FOREIGN KEY (admin_id) REFERENCES member(member_id),
    CONSTRAINT chk_notice_status CHECK (status IN ('VISIBLE', 'HIDDEN', 'DELETED')),

    INDEX idx_notice_status_created (status, created_at)
);
```

---

## 11. 인프라 테이블

### ShedLock [V3]

```sql
CREATE TABLE shedlock (
    name VARCHAR(64) NOT NULL PRIMARY KEY,
    lock_until TIMESTAMP(3) NOT NULL,
    locked_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    locked_by VARCHAR(255) NOT NULL
);
```

> 경매 마감 등 `@Scheduled` 작업의 분산 락(ShedLock). 다중 인스턴스 중복 실행 방지.

---

## 12. 변경 이력 (수정본 → 최종본)

| 마이그레이션 | 변경 | 내용 |
| --- | --- | --- |
| V2 | 데이터 | 관리자 계정 시드(`admin@nanum.local`) |
| V3 | 신규 | `shedlock` 테이블 (스케줄러 분산 락) |
| V4 | 인덱스 | `idx_post_member_created`, `idx_bid_member_created` (마이페이지 목록) |
| **V5** | **신규** | **`wallet`** — 충전형 포인트 지갑(available/held/version) |
| **V6** | **신규** | **`point_ledger`** — 포인트 원장(DEPOSIT/HOLD/RELEASE/SETTLE/BUYNOW) |
| **V7** | **신규** | **`wallet_charge`** — 지갑 충전(Toss PG) 트랜잭션 |
| **V8** | 강화 | `member.payment_customer_key` 추가, `wallet_charge` 충전 신뢰성 컬럼·상태값 확장 |
| V9 | CHECK | `notification` 타입에 `AUCTION_EXTENDED` 추가 |
| V10 | 데이터 | 기존 회원 지갑 백필 |
| V11 | 컬럼 | `donation_candidate.message` 추가(나눔 신청 메시지) |
| V12 | CHECK | `notification` 타입 확장(`DONATION_APPLIED`/`BID_PLACED`/`THANKS_MESSAGE_RECEIVED`) |
| V13 | 컬럼 | `chat_room.last_message_id` 추가 + 인덱스 |

### 핵심 모델 전환 — 충전형 지갑 (Sprint W)
- **이전**: 입찰마다 입찰가를 PG로 직접 결제 → `payment`가 실제 금액 보관.
- **최종**: 사용자가 **`wallet`에 미리 충전**(`wallet_charge`=PG) → 입찰 시 `available→held` 보관 → 상위 입찰/취소 시 `held→available` 환불(release) → 거래 완료 시 구매자 `held` → 판매자 `available` 정산(settle). 모든 이동은 `point_ledger`에 원장 기록. `payment`는 입찰별 **상태(HELD/SETTLED/REFUNDED)** 만 기록.

### 미반영 (확인 필요)
- **카카오맵 거래장소 지정**: 현재 스키마(V1~V13)에 거래장소 좌표/주소 컬럼 없음. 해당 기능 병합 시 신규 마이그레이션 필요(예: `chat_room` 또는 별도 `trade_location` 테이블).
