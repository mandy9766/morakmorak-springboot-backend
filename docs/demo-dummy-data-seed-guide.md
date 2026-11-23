# Demo Dummy Data Seed Guide

이 문서는 시연용 더미데이터를 생성할 때 따르는 고정 기준이다.
사용자가 "이 문서 기준으로 더미 만들어줘"라고 요청하면, 아래 기준을 먼저 읽고 더미 seed 파일 또는 생성 스크립트를 만든다.

## 목표

- 더미 계정 5개
- 게시물 44개
  - 강남구: 경매 20개, 나눔 10개
  - 서대문구: 경매 10개, 나눔 4개
- 목록, 상세, 경매 입찰, 나눔 신청, 찜, 채팅, 마이페이지 일부가 자연스럽게 보이는 시연 데이터
- 운영 데이터가 아니라 로컬/개발 DB 시연 전용 데이터

## 생성 방식

기본 생성 방식은 **SQL seed 파일**이다.

- 기존 Flyway 마이그레이션(`src/main/resources/db/migration/V*.sql`)은 수정하지 않는다.
- 별도 실행용 SQL 파일을 만든다.
  - 권장 경로: `_workspace/demo-seed.sql`
  - 사용자가 Flyway 기반 자동 주입을 명확히 원할 때만 새 마이그레이션 추가 여부를 다시 확인한다.
- seed는 가능한 한 재실행 가능하게 만든다.
  - demo 데이터만 삭제/재생성한다.
  - demo 데이터 식별 기준은 `member.email LIKE 'demo%@nanum.test'` 또는 이미지 URL prefix `/static/uploads/demo/`이다.
  - 일반 사용자 데이터는 삭제하지 않는다.
- 직접 SQL insert 시 회원 비밀번호는 평문 저장 금지.
  - 모든 demo 계정 비밀번호는 `Password123!`로 통일한다.
  - `Password123!`에 대한 BCrypt hash를 생성해 `member.password`에 저장한다.
  - hash는 Spring Security `BCryptPasswordEncoder`와 호환되어야 한다.

## 이미지 위치

사용자가 이미지를 직접 넣는 기준 디렉터리:

```text
uploads/demo/product/
uploads/demo/profile/
```

애플리케이션 기본 정적 매핑:

```text
로컬 파일: ./uploads/**
공개 URL:  /static/uploads/**
```

DB에 저장할 URL 형식:

```text
/static/uploads/demo/product/item_auction_gangnam_01.jpg
/static/uploads/demo/profile/profile_01.jpg
```

이미지 확장자는 `jpg`, `jpeg`, `png`, `webp` 중 하나를 사용한다.
파일명은 가능하면 아래 규칙을 따른다.

```text
profile_01.jpg ... profile_05.jpg

item_auction_gangnam_01.jpg ... item_auction_gangnam_20.jpg
item_donation_gangnam_01.jpg ... item_donation_gangnam_10.jpg
item_auction_seodaemun_01.jpg ... item_auction_seodaemun_10.jpg
item_donation_seodaemun_01.jpg ... item_donation_seodaemun_04.jpg
```

최소 필요 사진:

- 프로필 사진 5장
- 물품 사진 44장

권장 사진:

- 프로필 사진 5장
- 물품 사진 70장
  - 게시물 대표 이미지는 44장으로 채운다.
  - 남는 이미지는 인기 경매글과 상세 시연용 게시물에 2~3장씩 추가한다.

사진이 부족하면 같은 카테고리 안에서 재사용할 수 있지만, 첫 화면에 반복이 티 나지 않도록 대표 이미지는 최대한 다르게 배치한다.

## 더미 계정

계정은 5개를 고정 생성한다.

| 순번 | 이메일 | 비밀번호 | 닉네임 | 기본 지역 | 프로필 이미지 |
|---:|---|---|---|---|---|
| 1 | `demo1@nanum.test` | `Password123!` | `강남정리왕` | 강남구 | `/static/uploads/demo/profile/profile_01.jpg` |
| 2 | `demo2@nanum.test` | `Password123!` | `서대문살림러` | 서대문구 | `/static/uploads/demo/profile/profile_02.jpg` |
| 3 | `demo3@nanum.test` | `Password123!` | `책장비우는민지` | 강남구 | `/static/uploads/demo/profile/profile_03.jpg` |
| 4 | `demo4@nanum.test` | `Password123!` | `전자기기덕후` | 서대문구 | `/static/uploads/demo/profile/profile_04.jpg` |
| 5 | `demo5@nanum.test` | `Password123!` | `나눔하는준호` | 강남구 | `/static/uploads/demo/profile/profile_05.jpg` |

회원 상태:

- `role = 'USER'`
- `status = 'ACTIVE'`
- `temperature`는 36.5~39.5 사이로 조금씩 다르게 준다.

지갑:

- 5명 모두 지갑을 생성한다.
- 시연 입찰이 가능하도록 각 계정에 사용 가능 포인트 `300000` 이상을 지급한다.
- 입찰/즉시구매/완료 샘플을 생성하면 wallet balance, held balance, point ledger가 서로 맞아야 한다.

## 게시물 분포

총 44개 게시물을 생성한다.

| 지역 | 경매 | 나눔 | 합계 |
|---|---:|---:|---:|
| 강남구 | 20 | 10 | 30 |
| 서대문구 | 10 | 4 | 14 |
| 합계 | 30 | 14 | 44 |

게시물 작성자는 5개 demo 계정에 고르게 분산한다.
자기 게시물에 자기 계정이 입찰하거나 나눔 신청하지 않도록 한다.

게시물 공통 상태:

- 기본 `post.status = 'OPEN'`
- 기본 `trade_type`은 경매 `AUCTION`, 나눔 `DONATION`
- 제목은 실제 중고거래처럼 짧고 자연스럽게 작성한다.
- 본문은 다음 정보를 포함한다.
  - 사용 기간 또는 보관 기간
  - 상태
  - 구성품/흠집 여부
  - 희망 거래 위치
  - 경매 또는 나눔 조건

## 카테고리 비율

전체 게시물 기준으로 아래 비율에 가깝게 배치한다.

| 카테고리 | 비율 | 44개 기준 권장 수 |
|---|---:|---:|
| 전자기기 | 30% | 13 |
| 생활용품 | 25% | 11 |
| 가구/인테리어 | 15% | 7 |
| 의류/잡화 | 15% | 7 |
| 도서/취미 | 10% | 4 |
| 기타 | 5% | 2 |

카테고리 값은 현재 서비스에서 쓰는 문자열과 맞춘다.
정확한 허용 목록이 코드/프론트에 있으면 그 값을 우선한다.

## 경매 데이터 기준

경매 게시물은 총 30개다.

상태 분포:

- 22개: 입찰 없는 `OPEN`
- 6개: 입찰 1~3건이 있는 `OPEN`
- 2개: 즉시구매가 설정된 인기 상품 느낌의 `OPEN`

즉시구매가:

- 총 10개 경매에만 `buy_now_price`를 설정한다.
- 즉시구매가는 시작가보다 충분히 높게 잡는다.
- 입찰이 들어간 경매의 `current_price`, `bid_count`, `winning_bid_id`는 bid/payment/wallet 상태와 일치해야 한다.

가격 기준:

- `start_price`: 5,000원~150,000원 사이
- `bid_unit`: 100
- 입찰가는 100원 단위
- 현재가는 시작가 이상

종료 시간 분포:

- 오늘 마감: 4개
- 내일 마감: 8개
- 3일 뒤 마감: 10개
- 7일 뒤 마감: 8개

SQL 생성 시점의 `NOW()`를 기준으로 상대 시간을 계산해도 된다.
모든 `OPEN` 경매의 `end_at`은 seed 실행 시점 이후여야 한다.

입찰 샘플:

- 6개 경매에 총 12~15건 정도 생성한다.
- 한 경매당 1~3건.
- 최신 최고가 bid만 `WINNING`, 이전 bid는 `OUTBID`.
- 최고 bid에 대응하는 payment는 `HELD`.
- 밀린 bid의 payment는 `REFUNDED`, `refund_reason = 'OUTBID'`.
- 지갑 ledger와 held/available balance가 payment 상태와 일치해야 한다.

## 나눔 데이터 기준

나눔 게시물은 총 14개다.

기본 상태:

- 대부분 `OPEN`.
- 시연용으로 5개 정도에 신청자를 넣는다.

신청 샘플:

- 나눔 14개 중 5개에 신청자 1~3명.
- 총 신청 수는 8~10개 정도.
- 기본 상태는 `WAITING`.
- 신청 메시지는 자연스럽게 작성한다.
  - 예: "근처라 오늘 저녁에 바로 가지러 갈 수 있어요."
  - 예: "자취방에 필요해서 신청합니다. 소중히 쓸게요."

거래/채팅 시연까지 만들 경우:

- 나눔 1개는 신청자 선택 완료 상태로 만든다.
- 선택된 candidate는 `SELECTED`, 나머지는 `REJECTED`.
- 해당 post는 `IN_TRADE` 또는 완료 샘플이면 `COMPLETED`.
- trade, chat_room, chat_room_read, message 상태를 함께 맞춘다.

## 찜 데이터 기준

찜은 목록/마이페이지가 자연스럽게 보이도록 10~15개 생성한다.

- 자기 게시물에는 찜하지 않는다.
- 한 게시물에 여러 명이 찜할 수 있다.
- `post.favorite_count`는 실제 `post_favorite` row 수와 일치해야 한다.

## 채팅/거래/감사 메시지 기준

기본 게시물만으로도 시연은 가능하지만, 아래 샘플을 추가하면 좋다.

거래 샘플:

- 경매 거래 1개: `IN_TRADE`
- 나눔 거래 1개: `IN_TRADE`
- 완료 거래 1개: `COMPLETED`

채팅 샘플:

- 거래 샘플마다 chat_room을 1개 생성한다.
- 각 채팅방에 시스템 메시지 1개와 일반 메시지 3~6개를 넣는다.
- 시스템 메시지는 반드시 `sender_id = NULL`, `message_type = 'SYSTEM'`.
- 일반 메시지는 `message_type = 'TEXT'`, `sender_id`가 참여자 중 한 명이어야 한다.
- `chat_room.last_message_content`, `last_message_at`은 마지막 메시지와 일치시킨다.
- `chat_room_read`는 판매자/구매자 둘 다 생성한다.

감사 메시지:

- 완료 거래 1개에 감사 메시지 1개를 생성한다.
- temperature_history도 거래 완료 양측 +0.5 기준으로 맞춘다.

## 데이터 정합성 체크리스트

더미 생성 후 아래를 확인한다.

- `member.email`, `member.nickname` 중복 없음
- demo 회원마다 wallet 존재
- post 44개 생성
- 강남구 30개, 서대문구 14개
- 경매 30개, 나눔 14개
- post thumbnail과 post_image 대표 이미지 URL이 존재하는 파일을 가리킴
- 경매 bid/payment/wallet 상태 일치
- 나눔 candidate 상태와 trade 상태 일치
- favorite_count와 post_favorite row 수 일치
- chat_room 참여자와 trade provider/receiver 일치
- SYSTEM message는 `sender_id IS NULL`
- 일반 message는 `sender_id IS NOT NULL`
- 완료 거래가 있으면 post/trade/auction/payment/wallet/temperature 상태가 함께 맞음

## 다음 구현 지시용 요약

더미 생성 요청을 받으면 다음 순서로 진행한다.

1. 이 문서를 UTF-8로 읽는다.
2. `docs/code-graph.md`에서 member, post, donation, auction, trade, chat, payment, wallet 앵커를 필요한 만큼 확인한다.
3. 현재 DB 스키마와 migration을 확인한다.
4. 이미지 파일이 `uploads/demo/product`, `uploads/demo/profile`에 있는지 확인한다.
5. 부족한 이미지는 사용자에게 알리거나 같은 카테고리 내에서 재사용한다.
6. `_workspace/demo-seed.sql` 또는 사용자가 지정한 seed 파일을 생성한다.
7. seed는 demo 데이터만 정리하고 재삽입하도록 작성한다.
8. 로컬 MySQL에 적용하는 명령은 사용자의 명시 요청을 받은 뒤 실행한다.

