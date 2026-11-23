# 경매 입찰: HikariCP 대기 발견 → MySQL 원인 확인 → Redis 진입 제어 실측

2026-10-28 로컬 재현 실험. **HikariCP 풀 포화와 동일 경매 행의 InnoDB 락 대기를 실제로 관측했고, Redis 진입 제어 적용 시 해당 락 대기와 목록 조회 지연이 줄었다.** 다만 Redis 적용 후에도 인증 조회 등의 커넥션 획득 대기는 남았다.

## 실험 조건과 비교 방법

- Windows 11, Java 17.0.19, Spring Boot 4.0.6, 논리 프로세서 22개.
- Docker Desktop의 테스트 전용 MySQL 8.4.13(`mysql:8.4`), Redis 7.4.11.
- HikariCP 최대·최소 유휴 커넥션 각 10개, connection timeout 30초.
- 같은 경매에 **200 VU가 30초간** 실제 HTTP 입찰을 반복. 각 경로를 **3회** 측정.
- 별도 2 VU가 `/api/posts?size=10`을 조회하고 응답 후 100ms 대기.
- 두 경로를 30 VU·4초씩 워밍업한 후 본 측정. 비교 순서는 MySQL→Redis, Redis→MySQL, MySQL→Redis.
- 매 단계마다 새 경매 사용. 동일한 입찰자 200명, 인증 필터·지갑·이벤트 처리를 유지.
- 기준선은 테스트 중 Redis AOP advisor만 제거. 같은 HTTP 컨트롤러, DB 트랜잭션, `SELECT ... FOR UPDATE`를 실행. Redis 경로는 기존 구현 그대로 사용.
- 트랜잭션 지연, 강제 장기 락, 느린 SQL을 삽입하지 않음. 스케줄러는 비활성화.
- 관측은 Hikari 25ms, MySQL 500ms. MySQL 관측은 애플리케이션 풀과 별도인 root 연결 사용.
- 제품 소스 기준 Git HEAD: `4b0b01a07e4665d20d9351cd16d9b56a44271b06`. 운영 소스·설정 변경 없음.

[실험 환경 원본](environment.json) · [재현 방법](../README-bid-pool-diagnostic.md) · [테스트 코드](../../src/test/java/com/ssafy/nanum/auction/benchmark/AuctionBidPoolDiagnosticTest.java)

## 1. HikariCP에서 커넥션 획득 대기를 먼저 발견

첫 번째 MySQL 기준선의 실제 수집 순서(Asia/Seoul):

| 시각 | 관측 |
|---|---|
| 12:28:18.746 | Active 10, Idle 0, Total 10, Max 10, Pending 32. 최초 풀 포화 표본 |
| 12:28:18.800 | 위 관측 후 MySQL 조사 시작 |
| 12:28:22.295 | Active 10, Idle 0, Pending 192 |
| 12:28:22.307 | 같은 시점에 인접한 DB 표본에서 동일 경매 행 WAITING 9개 확인 |

기준선에서는 풀 포화 표본이 나오기 전에는 MySQL 조사를 시작하지 않도록 구현했다. `summary.json`의 `firstPoolSaturation`과 `firstDatabaseInspectionAt`으로 순서를 검증할 수 있다.

Hikari Pending은 DB 연결을 아직 빌리지 못한 스레드 수다. 이번 실험은 실제 가용 커넥션 소진 및 획득 대기를 확인했으며, 커넥션 획득 timeout이나 HTTP 5xx가 발생했다는 의미는 아니다.

[Hikari 시계열](run1-mysql/hikari.csv) · [1차 기준선 요약](run1-mysql/summary.json)

## 2. MySQL에서 커넥션이 점유된 원인을 추적

`performance_schema.data_locks`에서 관측한 12:28:22.307 표본의 일부:

| PROCESSLIST_ID | 트랜잭션 ID | 테이블 | 인덱스 | 유형 | 모드 | 상태 | LOCK_DATA |
|---:|---:|---|---|---|---|---|---:|
| 9 | 12605 | auction | PRIMARY | RECORD | X,REC_NOT_GAP | WAITING | 3 |
| 12 | 12622 | auction | PRIMARY | RECORD | X,REC_NOT_GAP | WAITING | 3 |
| 15 | 12634 | auction | PRIMARY | RECORD | X,REC_NOT_GAP | WAITING | 3 |

동일 표본에서 총 9개 트랜잭션이 경매 PK 3의 배타 레코드 락을 기다렸다. 여기서 PK 3은 이번에 새로 만든 테스트 데이터이며, 과거 포트폴리오의 경매 데이터와는 별개다.

`performance_schema.data_lock_waits`에서도 요청 트랜잭션 `12605`, `12622` 등이 보유 트랜잭션 `12586`에 막혀 있는 관계를 확인했다. 단순히 대기 중인 락만 본 것이 아니라 차단 관계도 함께 수집했다.

`SHOW FULL PROCESSLIST`의 커넥션 ID 9, 10, 11 등에서는 실제로 다음 쿼리를 실행하고 있었다.

```sql
SELECT auction_id, post_id, start_price, current_price, ...
FROM auction
WHERE auction_id = 3
FOR UPDATE;
```

이때 Hikari가 Active로 집계한 애플리케이션 연결들이 이미 DB에 진입해 동일 행의 락을 기다리고 있었다. 남은 요청들은 Hikari에서 연결을 얻지 못한 채 대기했다. 별도 목록 조회도 같은 풀을 사용하기 때문에 함께 지연됐다.

세 번의 MySQL 기준선 모두 동일 경매 행의 락 대기가 최대 9개로 관측됐다.

[락·차단 관계·PROCESSLIST 원본](run1-mysql/mysql-snapshots.json)

## 3. Redis로 입찰 트랜잭션 진입을 제어하고 재측정

현재 구현의 경매별 Redis 락을 활성화했다. 락을 얻은 요청만 `AuctionConfirmProcessor`의 DB 트랜잭션에 진입한다. 150ms 안에 얻지 못하면 HTTP 409 `AUCTION_BID_BUSY`로 응답한다. DB의 `FOR UPDATE`는 유지한다.

| 반복 | 경로 | 전체 입찰 p95(ms) | 성공 입찰 p95(ms) | 목록 p95(ms) | Peak Pending | 경매 락 대기 최대 | 성공 입찰 수 |
|---|---|---:|---:|---:|---:|---:|---:|
| 1 | MySQL 기준선 | 4,074.91 | 4,114.85 | 2,120.12 | 192 | 9 | 1,671 |
| 1 | Redis | 255.97 | 193.72 | 95.15 | 167 | 0 | 466 |
| 2 | MySQL 기준선 | 3,968.06 | 3,978.91 | 2,574.38 | 192 | 9 | 1,575 |
| 2 | Redis | 190.75 | 110.68 | 36.68 | 158 | 0 | 516 |
| 3 | MySQL 기준선 | 4,074.07 | 4,082.25 | 2,457.78 | 192 | 9 | 1,523 |
| 3 | Redis | 188.72 | 106.09 | 36.48 | 172 | 0 | 520 |

각 실행에서 구한 p95의 **3회 중앙값**을 비교하면:

- 전체 입찰 p95: **4,074.07ms → 190.75ms**(약 95.3% 감소).
- 성공 입찰 p95: **4,082.25ms → 110.68ms**.
- 목록 조회 p95: **2,457.78ms → 36.68ms**(약 98.5% 감소).
- MySQL 경매 락 대기: 각 기준선 최대 9개. Redis 본 측정의 **총 183개 DB 표본에서는 0개**.
- HTTP 5xx, HTTP 전송 오류, DB 관측 오류: 본 측정 전 경로 0건.
- 목록 조회: 기준선 총 125건, Redis 총 1,424건 모두 HTTP 200.

서로 다른 실행의 p95를 중앙값으로 요약한 것이며, 모든 요청을 합쳐 새로 구한 p95가 아니다. 락 대기 0은 해당 표본에서 관측되지 않았다는 뜻이며, 모든 순간·모든 경로에서 DB 락 대기를 없앴다는 의미가 아니다.

[6회 요약 원본](summary.json) · [요청별 원본 예시](run1-redis/requests.csv)

## 응답 개선과 성공 처리량은 구분

전체 입찰 지표에는 400 업무 거절과 409 busy 응답이 포함된다. 3회 합계는 다음과 같다.

| 항목 | MySQL 기준선 | Redis |
|---|---:|---:|
| 전체 입찰 응답 | 6,924 | 103,852 |
| 성공 입찰(HTTP 200) | 4,769 | 1,502 |
| Redis busy 거절(HTTP 409) | 0 | 102,243 |

이번 개선의 핵심은 과도한 경쟁 요청을 빨리 거절해 장기 대기와 조회 피해를 줄이는 것이다. 성공 입찰 수도 감소했으므로 **성공 입찰 처리량이 증가했다는 결론은 낼 수 없다.** 빠른 거절을 포함한 전체 응답 처리율과 성공 처리율을 혼용하지 않는다.

## Redis 뒤에도 남은 HikariCP 대기 조사

Redis 적용 후 Peak Pending은 167, 158, 172로 남았다. `Active == Max && Idle == 0 && Pending > 0`인 표본 비율도 63.16%, 58.28%, 48.84%였다. 기준선은 99.03%, 98.89%, 99.34%였다. 이 비율은 표본 비율이며 정밀하게 적분한 점유 시간은 아니다.

12:29:33에 두 번째 Redis 실행 중 `jcmd Thread.print -l`을 수집했다. 커넥션을 기다리는 31개 스레드 중 29개는 다음 경로에 있었다. 나머지 1개는 입찰 트랜잭션 시작, 1개는 목록 조회 경로였다.

```text
HikariPool.getConnection
DataSourceTransactionManager.doBegin
MemberService$$SpringCGLIB$$0.getById
MemberStatusFilter.doFilterInternal
```

회원 상태 확인은 Redis 입찰 락보다 앞에서 DB를 조회한다. 따라서 Redis 적용 후에도 모든 요청이 DB를 전혀 사용하지 않고 거절되는 구조는 아니다. 이 덤프는 남아 있는 커넥션 획득 대기의 주요 위치를 직접 확인한 자료다. 인증 조회가 모든 커넥션 점유의 유일한 원인이라는 뜻은 아니다.

기준선에서도 별도로 스레드 덤프를 수집했다. 풀 대기 192개 중 111개는 회원 조회, 79개는 입찰 트랜잭션 시작, 2개는 목록 조회 경로에 있었다. 이는 같은 풀의 부족이 여러 요청 경로로 전파되는 현상과 일치한다.

[Redis 스레드 덤프](redis-thread-dump.txt) · [수집 시각](redis-thread-dump-time.txt) · [MySQL 기준선 덤프](mysql-thread-dump.txt)

**따라서 “Redis로 입찰 락 경합과 조회 지연을 완화했다”는 결론은 가능하지만, “Redis로 커넥션 풀 고갈을 완전히 해결했다”는 결론은 이번 결과와 맞지 않는다.**

## 검증과 자소서에 사용할 수 있는 표현

본 진단 테스트 통과: [JUnit 결과](verification-junit.xml). 모든 경매의 WINNING 단일성, 현재가 일치, 지갑 보관액 일치, 입찰자 지갑 총액 보존 위반 수는 각각 0이었다: [정합성 검사](integrity.json).

진단용 Spring 설정을 전용 프로필에 격리한 뒤, 같은 진단을 짧게 재실행하고 기존 입찰 통합 테스트 15개도 모두 통과했다: [최종 진단 재검증](post-profile-verification-junit.xml) · [기존 입찰 회귀 테스트](regression-auction-bid-junit.xml). 실험에 생성한 MySQL·Redis 컨테이너는 종료 후 제거했다.

> 경매 입찰 부하 테스트에서 HikariCP의 활성 커넥션이 최대치에 도달하고 커넥션 획득 대기가 발생하는 것을 확인했습니다. MySQL의 performance_schema와 PROCESSLIST를 조사한 결과, 동일 경매 행의 배타 락을 기다리는 트랜잭션들이 커넥션을 점유하고 있었습니다. 이에 경매별 Redis 락으로 입찰 트랜잭션 진입을 제어하고, 락 획득 실패 요청을 빠르게 반환해 목록 조회 지연을 완화했습니다.

위 문장은 **이번 재현 실험을 근거로 한 표현**이다. Hikari 지표는 이번에 추가 측정한 것이므로 과거에 측정한 것처럼 시점을 바꾸지 않는다. 과거 포트폴리오의 8.33초 → 275.12ms에 이번 Hikari 측정값을 결합하지 않는다.

부하 발생기·서버가 같은 호스트에서 실행됐고 Docker 네트워크 왕복도 포함된다. 이번 실험은 원인과 개선 효과의 로컬 재현이며 운영 환경의 절대 성능을 보장하지 않는다.
