# k6 Auction Bid Load Test

이 폴더는 경매 입찰 API 부하 테스트용이다.

## 준비

1. 백엔드를 실행한다.

```powershell
.\gradlew.bat bootRun
```

2. 테스트용 경매를 하나 만든다.

- 생성된 `auctionId`를 확인한다.
- 경매 판매자는 k6가 생성할 입찰자 계정과 달라야 한다.
- `buyNowPrice`가 있다면 테스트 중 생성될 입찰가보다 충분히 크게 잡는다.

3. k6를 설치한다.

```powershell
winget install k6 --source winget
k6 version
```

## 실행

처음에는 기본 spike 모드로 10명이 한 번씩 동시에 입찰하게 실행한다.

```powershell
k6 run -e AUCTION_ID=1 -e VUS=10 -e USER_COUNT=10 -e ITERATIONS=1 k6/bid-spike.js
```

2분 동안 50명이 계속 입찰하게 하려면 load 모드를 쓴다.

```powershell
k6 run -e AUCTION_ID=1 -e MODE=load -e VUS=50 -e USER_COUNT=50 -e DURATION=2m k6/bid-spike.js
```

2분 동안 200명이 계속 입찰하게 하려면:

```powershell
k6 run -e AUCTION_ID=1 -e MODE=load -e VUS=200 -e USER_COUNT=200 -e DURATION=2m k6/bid-spike.js
```

로컬 웹 대시보드를 보고 싶으면:

```powershell
$env:K6_WEB_DASHBOARD="true"
k6 run -e AUCTION_ID=1 -e MODE=load -e VUS=50 -e USER_COUNT=50 -e DURATION=2m k6/bid-spike.js
```

## 테스트 계정

`bid-spike.js`는 `setup()` 단계에서 자동으로 테스트 입찰자 계정을 만든다.

- 이메일: `k6-bidder-{RUN_ID}-{번호}@example.com`
- 비밀번호: 기본 `K6pass1234`
- 회원 생성 후 로그인
- 각 회원 지갑에 기본 `100000000` 포인트 충전

같은 계정을 재사용하려면 `RUN_ID`를 고정한다.

```powershell
k6 run -e AUCTION_ID=1 -e RUN_ID=local001 -e VUS=10 -e USER_COUNT=10 k6/bid-spike.js
```

매번 새 계정을 만들려면 `RUN_ID`를 생략한다.

## 주요 옵션

| 옵션 | 기본값 | 설명 |
|---|---:|---|
| `BASE_URL` | `http://localhost:8081` | 백엔드 주소 |
| `AUCTION_ID` | 필수 | 부하 테스트 대상 경매 ID |
| `MODE` | `spike` | `spike`: VU별 지정 횟수 실행, `load`: 지정 시간 동안 지속 실행 |
| `VUS` | `10` | 동시 가상 사용자 수 |
| `USER_COUNT` | `VUS` | 생성/사용할 테스트 계정 수 |
| `ITERATIONS` | `1` | spike 모드에서 각 VU가 보낼 입찰 횟수 |
| `DURATION` | `2m` | load 모드 지속 시간 |
| `START_PRICE` | `10000` | 입찰 시작가 계산 기준 |
| `BID_STEP` | `100` | 입찰가 증가 단위 |
| `CHARGE_AMOUNT` | `100000000` | 각 테스트 계정 지갑 충전액 |
| `RUN_ID` | 현재 시각 | 테스트 계정 이메일 구분값 |

## 확인할 지표

- `http_reqs`: 전체 요청 수
- `http_req_duration`: 평균/p95/p99 응답 시간
- `http_req_failed`: 서버 에러 또는 예상 밖 실패율
- `auction_bid_success_total`: 성공 입찰 수
- `auction_bid_rejected_total`: 비즈니스 거절 수
- `auction_bid_server_error_total`: 서버 에러 수

성능 비교는 같은 `AUCTION_ID`, 같은 `MODE`, 같은 `VUS`, 같은 `DURATION` 조건에서 락/튜닝 적용 전후를 각각 실행해서 비교한다.
