# 포트폴리오 촬영용 입찰 경합 실험

Chrome / DBeaver / VS Code에서 실제 실행 결과를 촬영하기 위한 **로컬 재현**이다.
기존 개발 서버와 분리된 Testcontainers MySQL·Redis 및 별도 HTTP 서버를 사용한다.
제품 코드, 개발 DB, 기존 Redis의 데이터는 바꾸지 않는다.

## 고정 조건

| 항목 | 조건 |
|---|---|
| 개선 전 `baseline` | AuctionService의 Redis 분산락 advisor만 제외 |
| 개선 후 `redis` | 같은 advisor 복구 |
| 공통 경로 | 실제 HTTP API·인증·회원상태 검사·입찰 트랜잭션·MySQL FOR UPDATE 유지 |
| 본 측정 | 단일 경매 입찰 200VU + 목록 조회 2VU, 각각 60초 |
| 목록 조회 | `/api/posts?page=0&size=10&sort=LATEST`, 응답 후 100ms 대기 |
| HikariCP | maximum=10, minimumIdle=10 |
| 표시 이름 | 서비스 `morak`, 커넥션 풀 `morak-pool`, DB·앱 DB 계정 `morak` |
| Tomcat | 최대 작업 스레드 300, 전후 동일 |
| 데이터 | 입찰자 200명, 각 지갑 1조 포인트, 판매자 1명, 경매 11개·나눔 10개 |
| 입찰 대상 | 그중 동일한 경매 ID 1개, 시작가 1,000, 호가 단위 100, 즉시구매 없음 |
| 초기화 | 매 실행 전에 최초 SQL 전체 스냅샷 복원, 모든 테이블 CHECKSUM 일치 검증 |
| 제외 | 계정·지갑·게시글 생성 및 워밍업은 본 측정 밖에서 실행 |
| 워밍업 | baseline/redis 각각 입찰 30VU + 목록 2VU, 5초, 별도 결과 폴더 |
| 사전 점검 | baseline/redis 각각 입찰 4VU + 목록 2VU, 3초, 별도 결과 폴더 |
| 스케줄러 | 진단 Application에서 @EnableScheduling을 활성화하지 않음 |

60초는 요청을 발생시키는 구간이다. 이미 시작한 요청은 최대 60초 더 기다려 완료하고,
그 응답도 해당 실행 결과에 포함한다. 계정 생성·충전 HTTP 호출은 k6에 포함하지 않는다.
제안 입찰가는 k6 시나리오 전체 iteration 번호로 증가하지만 도착 순서는 달라질 수 있어
정상적인 `400 BID_PRICE_INVALID`가 발생할 수 있다. `409 AUCTION_BID_BUSY`도 별도 집계한다.
그 외 400/409, 인증 실패, 5xx, 전송 오류는 허용하지 않는다.

## 실행 (VS Code PowerShell, nanum 폴더)

최초 1회: Docker Desktop, JDK 17 toolchain, Node, frontend/app/node_modules가 필요하다.
프로젝트 전용 k6는 아래 명령으로 설치하며 전역 PATH를 변경하지 않는다.

```powershell
.\diagnostics\install-portfolio-k6.ps1
.\diagnostics\start-portfolio.ps1
```

VS Code 터미널에서 서버 로그를 직접 보면서 실행하려면 다음 명령을 사용한다.
Gradle 서버는 현재 터미널의 전경에서 실행되며, 별도 시작 도우미가 프론트와 두 모드 워밍업을 준비한다.

```powershell
.\diagnostics\start-portfolio.ps1 -Console
```

서버와 프론트를 켜고 두 모드 워밍업까지 수행한다. **본 측정은 시작하지 않는다.**
기본 Chrome 주소는 `http://127.0.0.1:15174/`다. 원래 개발 프론트와 별개이며,
임시 프록시와 렌더링 측정 플러그인을 사용한다. 서버·DB 포트는 빈 포트를 자동 배정한다.
결과 폴더는 `build/portfolio-yyyyMMdd-HHmmss`, 현재 폴더는 `build/portfolio-current.txt`에 기록한다.

```powershell
# 본 측정과 구분된 짧은 사전 점검
.\diagnostics\run-portfolio.ps1 -Mode baseline -Kind smoke
.\diagnostics\run-portfolio.ps1 -Mode redis -Kind smoke

# 촬영 준비가 된 뒤 실행: 각각 200 + 2 VU / 60초
.\diagnostics\run-portfolio.ps1 -Mode baseline
.\diagnostics\run-portfolio.ps1 -Mode redis
```

초기화와 모드 전환만 먼저 진행하고 부하는 대기시키려면 다음처럼 실행한다.
이후 `-PrepareOnly` 없이 같은 명령을 실행하면 준비된 실행을 이어서 시작한다.

```powershell
.\diagnostics\run-portfolio.ps1 -Mode baseline -PrepareOnly
# 크롬 Network 탭 촬영 준비 후:
.\diagnostics\run-portfolio.ps1 -Mode baseline
```

각 명령은 데이터 복원 → 체크섬 확인 → 해당 Redis 모드 선택 → k6 실행 → 요청 배출 대기
→ 정합성 검사 → 결과 요약 순서로 진행한다. 이전 실행이 끝나지 않았으면 다음 실행을 거부한다.
실험을 반복할 때도 같은 명령을 사용하면 매번 같은 원본 데이터에서 시작한다.
브라우저 조회는 자동 목록 2VU와 별도의 수동 관측 요청이다. 정식 비교 시에는 수동 조작도 전후 비슷하게 하거나,
성능 측정 실행과 촬영 실행을 나누어 기록한다.

## VS Code 로그와 자원 기록

터미널을 추가해 다음과 같이 실제 HikariCP DEBUG 로그를 관찰한다.

```powershell
$capture = [IO.File]::ReadAllText('build\portfolio-current.txt').Trim()
Get-Content "$capture\server.log" -Wait | Select-String 'Pool stats|PORTFOLIO'
```

Hikari 내부 Pool stats는 약 30초 간격이다. 촬영할 실행 도중의 시간과 run ID를 함께 남긴다.
1초 간격 실제 JVM CPU·힙·스레드·Hikari Active/Idle/Pending은 `$capture/jvm.csv`에 계속 기록된다.
CPU는 호스트 전체 논리 CPU 용량 기준이며 로컬 수치를 EC2 관측값으로 표시하지 않는다.
추가 Windows 프로세스 메모리·Docker 통계는 다음 기존 수집기를 별도 터미널에서 실행할 수 있다.

```powershell
.\diagnostics\watch-web-resources.ps1 -Directory $capture
```

## DBeaver

시작 명령에 표시되는 값 또는 `$capture/dbeaver-connection.json`으로 MySQL 연결을 만든다.
관측용 root 계정은 이 실험 컨테이너에만 존재하며 앱의 10개 커넥션 풀과 별도 연결이다.
드라이버에서 필요하면 `allowPublicKeyRetrieval=true`, `useSSL=false`를 설정한다.
autocommit을 유지하고 `diagnostics/portfolio-inspect.sql`을 열어 다음 순서로 실행한다.

1. 부하 진행 중 `SHOW FULL PROCESSLIST`: 동일 경매 ID, `FOR UPDATE`, 연결 ID와 상태 촬영.
2. 부하 진행 중 `data_locks`: 같은 `LOCK_DATA`, 서로 다른 트랜잭션, RECORD/X/WAITING 촬영.
3. 부하 진행 중 `data_lock_waits` 조인: 대기자와 차단자 관계 보조 증거 촬영.
4. 부하 종료 후 마지막 두 쿼리: 최고 입찰·현재가·최고 입찰자·보류금과 위반 행 0건 확인.

## Chrome

`http://127.0.0.1:15174/` → F12 → Network → No throttling, Disable cache → `/api/posts` 필터.
부하 중 목록을 재조회하고 Timing의 Waiting 및 전체 소요 시간을 촬영한다.
렌더링 플러그인은 응답 완료 → 데이터 준비 → Vue nextTick DOM 반영 → 두 번째 프레임 시점을 수집한다.
`DOMContentLoaded`를 목록 DOM 반영 시간으로 사용하지 않는다.

두 목록 섹션이 로드되면 `$capture/browser-*.json`에 실제 관측값이 저장된다.
구간에 `dataToDomMs`, `responseEndToDomMs`, `responseEndToSecondFrameMs`가 들어간다.
진단 전용 계측이라는 점을 표시하고, CPU profiling을 켠 촬영과 정식 측정도 구분한다.

## 결과와 종료

각 실행 폴더:

- `run.json`: 종류(warmup/smoke/measure), 실제 VU·시간, k6 버전, 스크립트 SHA256, 시작·종료 시각과 종료 코드.
- `initial-state.json`: 모든 테이블 초기 체크섬 일치 및 초기 입찰·지갑 상태.
- `metrics.csv`: k6의 원시 시계열. 전체 입찰·성공 입찰·거절 입찰·목록의 custom metric 포함.
- `k6-summary.json`: k6 원본 집계, `summary.json`: 정리한 집계, `report.txt`: 촬영용 텍스트 요약.
- `integrity.json`: WINNING 수·현재가·최고 입찰·지갑 보류금·지갑 총액·음수 잔액 위반 수.

전체 입찰 p95에는 거절 응답을 포함한다. 성공 입찰 p95와 성공·거절 건수도 같이 확인한다.
`http_req_duration`만 사용하면 입찰·목록이 섞이므로 결과 표에는 `bid_all_ms`, `list_ms`를 사용한다.
특정 과거 수치를 재현하기 위해 트랜잭션 sleep이나 강제 장기 락을 넣지 않는다.
본 실험은 로컬 재현이며 과거 EC2 실험의 수치나 당시 증거와 합쳐 표기하지 않는다.

```powershell
.\diagnostics\stop-portfolio.ps1
```

현재 실행이 종료된 상태에서만 사용한다. 테스트가 정상 종료하면서 자신이 만든 컨테이너를 정리한다.
촬영 서버는 최대 6시간 대기하며 재시작하면 새 컨테이너·포트·연결 정보가 생긴다.
토큰과 실험 계정 정보가 있는 build 산출물은 Git에 커밋하지 않는다.
