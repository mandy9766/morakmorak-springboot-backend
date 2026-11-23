# 경매 입찰 HikariCP → MySQL → Redis 진단 재현

실제 HTTP 입찰 API와 목록 조회 API를 동시에 호출하는 로컬 부하 실험이다.
테스트 전용 MySQL·Redis Testcontainers를 생성하고 종료 시 제거한다.
실행 중인 개발 DB나 Redis에는 연결하지 않는다.

## 실행

준비: JDK 17 이상(Gradle 실행), JDK 17 toolchain, 실행 중인 Docker Desktop.
프로젝트 루트 `nanum`에서 PowerShell로 실행한다.

```powershell
$env:NANUM_BID_DIAGNOSTIC = 'true'
$env:BID_DIAGNOSTIC_VUS = '200'
$env:BID_DIAGNOSTIC_READER_VUS = '2' # 목록 조회 VU. 입찰 200 VU만 실행하려면 '0'
$env:BID_DIAGNOSTIC_SECONDS = '30'
$env:BID_DIAGNOSTIC_REPEATS = '3'
.\gradlew.bat test --tests '*AuctionBidPoolDiagnosticTest' --console=plain --rerun-tasks
```

해당 환경변수가 없으면 이 테스트는 일반 테스트 실행에서 건너뛴다.
출력 위치는 `result/bid-pool-yyyyMMdd-HHmmss`이며 폴더 시각은 Asia/Seoul이다.
원시 로그의 ISO 시각은 UTC이다.

## 실험 순서

1. 실제 회원·지갑·경매 fixture를 생성한다. JWT 인증 및 회원 상태 확인 필터도 그대로 실행한다.
2. Redis를 끈 경로와 켠 경로를 각각 30 VU, 4초로 워밍업한다. 워밍업은 본 측정에서 제외한다.
3. 동일 경매에 200개 HTTP 입찰 사용자가 쉬지 않고 반복 요청한다. `BID_DIAGNOSTIC_READER_VUS`의 기본값은 2이며, 이 수만큼 별도 사용자가 `/api/posts?size=10`을 조회하고 각 응답 뒤 100ms 쉰다. 0으로 설정하면 목록 요청을 보내지 않는다. 실제 값은 환경 및 단계별 요약 JSON에 기록하고, 0인 실행에서는 목록 요청이 없음을 검증한다.
4. HikariPoolMXBean의 Active/Idle/Total/Max/Pending을 25ms 주기로 수집한다.
5. MySQL 기준선에서는 `Active == Max && Idle == 0 && Pending > 0`이 먼저 관측된 후에만 MySQL 조사를 시작한다. 독립적인 root 관측 연결로 `data_locks`, `data_lock_waits`, `SHOW FULL PROCESSLIST`를 500ms 주기로 수집한다. 관측 연결은 애플리케이션 풀을 사용하지 않는다.
6. Redis 적용 경로에서는 처음부터 동일한 DB 정보를 수집해 원인이 줄었는지 비교한다.
7. 3개 비교 쌍을 실행하며 순서는 MySQL→Redis, Redis→MySQL, MySQL→Redis로 교차한다. 각 단계는 새 경매를 사용한다.
8. 각 경매의 WINNING 1건, 현재가·최고 입찰 일치, 지갑 보관액·잔액 정합성을 검증한다.

기준선은 테스트 안에서 `AuctionService` 프록시의 `DistributedLockAspect` advisor만 임시 제거한다.
실제 HTTP 컨트롤러, 인증 필터, `NOT_SUPPORTED` 경계, `AuctionConfirmProcessor` 트랜잭션,
MySQL `FOR UPDATE`, 지갑 처리와 이벤트 리스너는 그대로 실행한다.
`finally`에서 advisor를 복원한다. 운영 코드와 운영 설정을 수정하지 않는다.
트랜잭션에 sleep, 강제 장기 락, 지연 SQL을 넣지 않는다. 스케줄러는 이 실험에서 비활성화한다.

## 산출물

| 파일 | 내용 |
|---|---|
| `environment.json` | 버전, 풀 크기, VU, 반복 횟수, 수집 주기 |
| `summary.json` | 본 실험 전체 요약 |
| `<단계>/hikari.csv` | 시각별 Active/Idle/Total/Max/Pending |
| `<단계>/mysql-snapshots.json` | 풀 지표와 연결된 락 대기, 차단 관계, PROCESSLIST |
| `<단계>/requests.csv` | 요청별 종류·상태·업무 코드·실제 HTTP 응답 시간 |
| `<단계>/summary.json` | 전체·성공·거절 입찰 및 목록 조회의 p50/p95/p99 |
| `<단계>/observer-errors.json` | 관측 실패 기록 |
| `integrity.json` | 데이터 정합성 검사 결과(각 위반 수 0이면 통과) |

## 해석 범위

- Hikari Pending은 커넥션을 **아직 얻지 못한 스레드**, MySQL WAITING은 커넥션을 **이미 얻은 트랜잭션**의 락 대기다.
- 두 종류의 대기가 실제로 관측되어야 풀 대기와 락 경합을 연결할 수 있다. 테스트는 기준선에서 둘 다 관측되지 않으면 실패한다.
- Hikari 값은 각각 읽은 순간값이다. DB 쿼리 역시 순차 실행되므로 하나의 원자적 스냅샷은 아니다. 수집 시각과 인접 표본을 함께 해석한다.
- Redis를 켜도 인증 필터의 회원 조회 등은 Redis 락보다 먼저 DB를 사용한다. Pending이 계속 관측되면 풀 부족이 완전히 해소됐다고 쓰면 안 된다.
- 전체 입찰 응답 시간에는 HTTP 400 업무 거절과 HTTP 409 busy 응답이 포함된다. 성공 요청의 응답 시간·성공 건수도 따로 확인해야 한다.
- 응답 처리율은 거절 포함 요청 수를 마지막 응답 완료까지의 시간으로 나눈 값이다. 낙찰·성공 입찰 처리량을 뜻하지 않는다.
- 부하 발생기와 서버가 같은 Windows 호스트에서 실행되고 MySQL·Redis는 Docker Desktop을 경유한다. 운영 환경의 절대 성능을 뜻하지 않는다.
- 기존 포트폴리오의 8.33초 → 275.12ms는 별도 과거 실험이다. 이 실험의 관측 로그를 과거 실험의 지표처럼 합쳐 쓰지 않는다.
