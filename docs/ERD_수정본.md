# ERD 설계서 (수정본)

# 최종 실행 순서

```
1. member
2. post
3. post_image
4. post_favorite
5. donation_candidate
6. auction
7. bid
8. trade
9. chat_room
10. chat_room_read
11. message
12. payment
13. temperature_history
14. thanks_message
15. notification
16. report
17. notice
18. auction.winning_bid_id FK 추가
```

## Member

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
    last_login_at DATETIME,
    withdrawn_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_member_role
        CHECK (role IN ('USER', 'ADMIN')),

    CONSTRAINT chk_member_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'WITHDRAWN'))
);
```

## Post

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
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    INDEX idx_post_status_created (status, created_at)
);
```

## Post Image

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
        FOREIGN KEY (post_id)
        REFERENCES post(post_id),

    INDEX idx_post_image_post_sort (post_id, sort_order)
);
```

## Post Favorite

```sql
CREATE TABLE post_favorite (
    favorite_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_post_favorite_post
        FOREIGN KEY (post_id)
        REFERENCES post(post_id),

    CONSTRAINT fk_post_favorite_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_post_favorite
        UNIQUE (post_id, member_id),

    INDEX idx_post_favorite_member_created (member_id, created_at)
);
```

> `post.favorite_count`는 어플리케이션 레벨에서 찜 추가/취소 시 동기화한다.

## Donation Candidate

```sql
CREATE TABLE donation_candidate (
    candidate_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'WAITING',

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    selected_at DATETIME,
    canceled_at DATETIME,

    CONSTRAINT chk_donation_candidate_status
        CHECK (status IN ('WAITING', 'SELECTED', 'REJECTED', 'CANCELED')),

    CONSTRAINT fk_donation_candidate_post
        FOREIGN KEY (post_id)
        REFERENCES post(post_id),

    CONSTRAINT fk_donation_candidate_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_donation_candidate
        UNIQUE (post_id, member_id)
);
```

## Auction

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
        FOREIGN KEY (post_id)
        REFERENCES post(post_id),

    INDEX idx_auction_status_end_at (status, end_at)
);
```

> `winner_id`는 `winning_bid_id`로 조회 가능하므로 중복 컬럼을 제거함.
> `winning_bid_id` FK는 순환 참조 때문에 `auction`, `bid` 생성 후 따로 추가.

## Bid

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
        FOREIGN KEY (auction_id)
        REFERENCES auction(auction_id),

    CONSTRAINT fk_bid_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    INDEX idx_bid_auction_created (auction_id, created_at),
    INDEX idx_bid_auction_price (auction_id, bid_price DESC)
);
```

> 입찰 1건마다 결제(`payment`)가 1건 생성되어 입찰가가 에스크로로 보관된다.
> `OUTBID`로 밀린 입찰의 결제는 즉시 환불되고, 최종 `WON` 입찰의 결제만 거래 완료 시 판매자에게 정산된다.

## Trade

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

    CONSTRAINT fk_trade_post
        FOREIGN KEY (post_id)
        REFERENCES post(post_id),

    CONSTRAINT fk_trade_auction
        FOREIGN KEY (auction_id)
        REFERENCES auction(auction_id),

    CONSTRAINT fk_trade_donation_candidate
        FOREIGN KEY (donation_candidate_id)
        REFERENCES donation_candidate(candidate_id),

    CONSTRAINT fk_trade_provider
        FOREIGN KEY (provider_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_trade_receiver
        FOREIGN KEY (receiver_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_trade_auction
        UNIQUE (auction_id),

    CONSTRAINT uk_trade_donation_candidate
        UNIQUE (donation_candidate_id),

    CONSTRAINT chk_trade_different_members
        CHECK (provider_id <> receiver_id),

    CONSTRAINT chk_trade_type
        CHECK (trade_type IN ('DONATION', 'AUCTION')),

    CONSTRAINT chk_trade_status
        CHECK (status IN ('CREATED', 'IN_TRADE', 'COMPLETED', 'CANCELED')),

    CONSTRAINT chk_trade_final_price
        CHECK (final_price >= 0),

    CONSTRAINT chk_trade_reference_by_type
        CHECK (
            (
                trade_type = 'DONATION'
                AND donation_candidate_id IS NOT NULL
                AND auction_id IS NULL
            )
            OR
            (
                trade_type = 'AUCTION'
                AND auction_id IS NOT NULL
                AND donation_candidate_id IS NULL
            )
        ),

    INDEX idx_trade_provider_status (provider_id, status),
    INDEX idx_trade_receiver_status (receiver_id, status),
    INDEX idx_trade_post_status (post_id, status)
);
```

## Chat Room

```sql
CREATE TABLE chat_room (
    chat_room_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trade_id BIGINT NOT NULL,

    seller_id BIGINT NOT NULL,
    buyer_id BIGINT NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    last_message_content VARCHAR(500),
    last_message_at DATETIME,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_chat_room_status
        CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELED', 'BLOCKED')),

    CONSTRAINT fk_chat_room_trade
        FOREIGN KEY (trade_id)
        REFERENCES trade(trade_id),

    CONSTRAINT fk_chat_room_seller
        FOREIGN KEY (seller_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_chat_room_buyer
        FOREIGN KEY (buyer_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_chat_room_trade
        UNIQUE (trade_id),

    CONSTRAINT chk_chat_room_different_members
        CHECK (seller_id <> buyer_id),

    INDEX idx_chat_room_seller_last_message (seller_id, last_message_at),
    INDEX idx_chat_room_buyer_last_message (buyer_id, last_message_at)
);
```

> 네이밍을 `owner_id` / `partner_id`에서 `seller_id` / `buyer_id`로 변경.
> 나눔의 경우 나눔자가 `seller_id`, 받는 사람이 `buyer_id`로 매핑된다.
> `trade.provider_id` → `seller_id`, `trade.receiver_id` → `buyer_id`로 일관성 유지.

## Chat Room Read

```sql
CREATE TABLE chat_room_read (
    chat_room_read_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_room_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,

    last_read_message_id BIGINT,
    last_read_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_chat_room_read_chat_room
        FOREIGN KEY (chat_room_id)
        REFERENCES chat_room(chat_room_id),

    CONSTRAINT fk_chat_room_read_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_chat_room_read
        UNIQUE (chat_room_id, member_id)
);
```

> 채팅방 참여자별로 마지막으로 읽은 메시지 ID를 기록.
> 안 읽은 메시지 수는 `message_id > last_read_message_id` 조건으로 계산.

## Message

```sql
CREATE TABLE message (
    message_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_room_id BIGINT NOT NULL,
    sender_id BIGINT,

    content TEXT NOT NULL,
    message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',

    deleted_at DATETIME,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_message_chat_room
        FOREIGN KEY (chat_room_id)
        REFERENCES chat_room(chat_room_id),

    CONSTRAINT fk_message_sender
        FOREIGN KEY (sender_id)
        REFERENCES member(member_id),

    CONSTRAINT chk_message_type
        CHECK (message_type IN ('TEXT', 'IMAGE', 'SYSTEM')),

    CONSTRAINT chk_message_sender
        CHECK (
            (message_type = 'SYSTEM' AND sender_id IS NULL)
            OR (message_type <> 'SYSTEM' AND sender_id IS NOT NULL)
        ),

    INDEX idx_message_chat_room_created_id (chat_room_id, created_at, message_id)
);
```

> 시스템 메시지는 sender_id가 NULL이며 message_type이 'SYSTEM'인 경우만 허용.

## Payment

> 경매 에스크로 결제 모델: 결제는 **입찰(bid) 단위**로 생성된다. 입찰 시 입찰가가 결제되어 플랫폼이 보관(`HELD`)하고,
> 상위 입찰/거래 취소 시 환불(`REFUNDED`), 거래 완료 시 판매자에게 정산(`SETTLED`)된다.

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

    CONSTRAINT fk_payment_bid
        FOREIGN KEY (bid_id)
        REFERENCES bid(bid_id),

    CONSTRAINT fk_payment_auction
        FOREIGN KEY (auction_id)
        REFERENCES auction(auction_id),

    CONSTRAINT fk_payment_trade
        FOREIGN KEY (trade_id)
        REFERENCES trade(trade_id),

    CONSTRAINT fk_payment_payer
        FOREIGN KEY (payer_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_payment_payee
        FOREIGN KEY (payee_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_payment_bid
        UNIQUE (bid_id),

    CONSTRAINT uk_payment_trade
        UNIQUE (trade_id),

    CONSTRAINT chk_payment_status
        CHECK (status IN ('HELD', 'REFUNDED', 'SETTLED')),

    CONSTRAINT chk_payment_amount
        CHECK (amount > 0),

    INDEX idx_payment_auction_status (auction_id, status),
    INDEX idx_payment_payer_status (payer_id, status),
    INDEX idx_payment_status_created (status, created_at)
);
```

> `uk_payment_bid`: 입찰 1건당 결제 1건. `payer_id`=입찰자, `payee_id`=판매자.
> `status` 흐름: `HELD`(입찰 성공·에스크로 보관) → `REFUNDED`(상위 입찰/거래 취소) 또는 `SETTLED`(거래 완료·판매자 정산).
> `trade_id`는 낙찰·즉시구매로 거래가 생성될 때 **낙찰 입찰의 결제 건에만** 채워진다. `uk_payment_trade`가 거래당 정산 결제 1건을 보장한다.
> `refund_reason`: 환불 사유 (`OUTBID` 상위 입찰 / `TRADE_CANCELED` 거래 취소 / `BID_REJECTED` 입찰 무효).
> PG 승인이 실패한 입찰은 입찰 자체가 성립하지 않으므로 payment row를 남기지 않는다.

## Temperature History

```sql
CREATE TABLE temperature_history (
    temperature_history_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    trade_id BIGINT NOT NULL,

    change_value DECIMAL(4,1) NOT NULL,
    reason VARCHAR(50) NOT NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_temperature_history_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_temperature_history_trade
        FOREIGN KEY (trade_id)
        REFERENCES trade(trade_id),

    CONSTRAINT chk_temperature_change_value
        CHECK (change_value <> 0),

    INDEX idx_temperature_history_member_created (member_id, created_at)
);
```

## Thanks Message

```sql
CREATE TABLE thanks_message (
    thanks_message_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trade_id BIGINT NOT NULL,

    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,

    content TEXT NOT NULL,

    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_thanks_message_trade
        FOREIGN KEY (trade_id)
        REFERENCES trade(trade_id),

    CONSTRAINT fk_thanks_message_sender
        FOREIGN KEY (sender_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_thanks_message_receiver
        FOREIGN KEY (receiver_id)
        REFERENCES member(member_id),

    CONSTRAINT uk_thanks_message_trade_sender
        UNIQUE (trade_id, sender_id),

    CONSTRAINT chk_thanks_message_different_members
        CHECK (sender_id <> receiver_id),

    INDEX idx_thanks_message_receiver_created (receiver_id, created_at)
);
```

## Notification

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

    CONSTRAINT fk_notification_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_notification_target_post
        FOREIGN KEY (target_post_id)
        REFERENCES post(post_id),

    CONSTRAINT fk_notification_target_trade
        FOREIGN KEY (target_trade_id)
        REFERENCES trade(trade_id),

    CONSTRAINT fk_notification_target_chat_room
        FOREIGN KEY (target_chat_room_id)
        REFERENCES chat_room(chat_room_id),

    CONSTRAINT chk_notification_type
        CHECK (type IN (
            'DONATION_SELECTED',
            'BID_OUTBID',
            'AUCTION_WON',
            'BUY_NOW_CONFIRMED',
            'PAYMENT_COMPLETED',
            'SETTLEMENT_COMPLETED',
            'TRADE_CANCELED',
            'CHAT_NEW_MESSAGE',
            'REPORT_PROCESSED'
        )),

    INDEX idx_notification_member_created (member_id, created_at DESC),
    INDEX idx_notification_member_unread (member_id, is_read, created_at DESC)
);
```

> 알림 발송 대상 이벤트: 나눔 신청자 선택, 입찰 밀림(환불), 낙찰 확정, 즉시구매 확정, 거래 완료, 판매자 정산, 거래 취소, 채팅 새 메시지, 신고 처리 결과.

## Report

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

    CONSTRAINT fk_report_reporter
        FOREIGN KEY (reporter_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_report_target_member
        FOREIGN KEY (target_member_id)
        REFERENCES member(member_id),

    CONSTRAINT fk_report_target_post
        FOREIGN KEY (target_post_id)
        REFERENCES post(post_id),

    CONSTRAINT fk_report_target_chat_room
        FOREIGN KEY (target_chat_room_id)
        REFERENCES chat_room(chat_room_id),

    CONSTRAINT fk_report_target_message
        FOREIGN KEY (target_message_id)
        REFERENCES message(message_id),

    CONSTRAINT fk_report_processed_by
        FOREIGN KEY (processed_by)
        REFERENCES member(member_id),

    CONSTRAINT chk_report_status
        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),

    CONSTRAINT chk_report_target_exactly_one
        CHECK (
            (CASE WHEN target_member_id IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN target_post_id IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN target_chat_room_id IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN target_message_id IS NOT NULL THEN 1 ELSE 0 END) = 1
        ),

    INDEX idx_report_status_created (status, created_at),
    INDEX idx_report_reporter_created (reporter_id, created_at)
);
```

## Notice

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

    CONSTRAINT fk_notice_admin
        FOREIGN KEY (admin_id)
        REFERENCES member(member_id),

    CONSTRAINT chk_notice_status
        CHECK (status IN ('VISIBLE', 'HIDDEN', 'DELETED')),

    INDEX idx_notice_status_created (status, created_at)
);
```

## auction.winning_bid_id FK 추가

`auction.winning_bid_id` FK는 순환 참조 때문에 `auction`, `bid` 생성 후 따로 추가.

```sql
ALTER TABLE auction
ADD CONSTRAINT fk_auction_winning_bid
FOREIGN KEY (winning_bid_id)
REFERENCES bid(bid_id);
```

---

# 변경 사항 요약

| 변경 | 내용 |
| --- | --- |
| `auction.winner_id` 제거 | `winning_bid_id`로 조회 가능하여 중복 컬럼 삭제 |
| `chat_room` 컬럼명 변경 | `owner_id` → `seller_id`, `partner_id` → `buyer_id` |
| `chat_room` CHECK 추가 | seller와 buyer가 동일 회원이 될 수 없음 |
| `chat_room_read` 신규 | 채팅방 참여자별 마지막 읽은 메시지 추적 |
| `message` CHECK 추가 | SYSTEM 메시지는 sender_id NULL, 그 외는 NOT NULL |
| `message` 타입 CHECK | TEXT, IMAGE, SYSTEM만 허용 |
| `상태값 CHECK 추가` | member/post/donation_candidate/auction/bid/chat_room 상태 및 타입 제약 추가 |
| `payment` 에스크로 모델 전환 | 결제를 거래 단위 → **입찰 단위**로 변경. 입찰 시 결제·보관, 상위 입찰 시 환불, 거래 완료 시 판매자 정산 |
| `payment` 상태값 변경 | `READY/PAID/FAILED/CANCELED` → `HELD/REFUNDED/SETTLED` |
| `payment` 컬럼 개편 | `bid_id`/`auction_id` FK 추가, `pg_refund_key`/`refund_reason`/`held_at`/`refunded_at`/`settled_at` 추가, `retry_count`/`fail_reason`/`cancel_reason`/`requested_at` 제거 |
| `trade` 상태값 축소 | `PAYMENT_READY` 제거 (입찰 시 결제되므로 판매자 결제 요청 단계 불필요) |
| `notification` 타입 변경 | `PAYMENT_REQUESTED` 제거, `SETTLEMENT_COMPLETED`(판매자 정산 완료) 추가 |
| `notification` 신규 | 알림 기능 테이블 추가 |
| `report` 대상 제약 강화 | 신고 대상은 회원/게시글/채팅방/메시지 중 정확히 1개만 허용 |
| `post_favorite` 인덱스 추가 | 내 찜 목록 조회용 `idx_post_favorite_member_created` |
| `bid` 인덱스 추가 | 최고가 조회용 `idx_bid_auction_price` |
