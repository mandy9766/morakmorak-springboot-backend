# 웹/API 지연과 서버 CPU·메모리·GC·스레드 추가 검증

2026-10-28 추가 재현 실험이다. 앞선 부하 테스트에서 수집하지 않았던 API 첫 바이트 시간과 서버 자원을 별도로 측정했다. **입찰 부하 중 API 자체의 지연을 확인했고, 장애 재현 구간의 주된 대기 위치가 HikariCP 커넥션 획득이라는 직접적인 스레드 근거를 얻었다.**

## 검증 범위

- 브라우저 도구가 Windows에서 현재 URL을 확실히 검증하지 못해 UI 제어를 중단했다. 이후 브라우저 조작을 재시도하거나 우회하지 않았다.
- 따라서 **F12 Network 화면을 직접 확인한 결과가 아니며, Vue 렌더링 시간·브라우저 메인 스레드·화면 반응성을 직접 측정하지 않았다.**
- 대신 실제 Vue/Vite 개발 서버의 HTML, 같은 서버를 경유한 목록 API, 백엔드에 직접 연결한 같은 API의 HTTP 타이밍을 `curl.exe --write-out '%{json}'`으로 측정했다.
- 첫 바이트 시간(TTFB), TCP 연결 시간, 응답 완료 시간을 분리해 **API 응답 자체가 지연되는지** 검증했다. 렌더링 문제가 전혀 없다고 단정하지 않는다.

## 실험 조건

- Spring Boot 4.0.6 / Java 17.0.19 / Windows. 서버 JVM PID 11168.
- 논리 프로세서 22개, 서버 테스트 JVM 최대 힙 **512MiB**. 이 값은 Gradle 테스트 JVM의 조건이며 운영 설정을 뜻하지 않는다.
- 실제 HTTP 입찰 **200 VU**. 부하 발생기는 **별도 Node 프로세스**다. 서버 JVM의 CPU·힙·스레드 지표에 부하 발생기 자체를 섞지 않았다.
- 연속 목록 조회 VU는 두지 않았다. 대신 각 구간에 5~8회의 순차 HTTP 진단 요청을 추가했다.
- Redis 진입 제어를 제거한 기준선은 입찰 120초, 적용한 대조 구간은 90초다. 이 실행은 자원 원인 확인용이며 같은 길이의 정식 성능 비교 실험으로 취급하지 않는다.
- 두 구간 사이와 부하 종료 뒤에도 유휴 상태를 관측했다.
- MySQL 8.4 및 Redis 7.4.11은 전용 Testcontainers다. 기존 개발 DB/Redis는 사용하지 않았다.
- CPU·힙·GC·Hikari 샘플은 JVM MXBean으로 약 1초 간격, 프로세스 Working Set과 Docker 통계는 별도 PowerShell 프로세스에서 약 2초 간격으로 수집했다.
- `jcmd Thread.print -l`, `jcmd GC.heap_info`, `jstat -gcutil` 원본을 보존했다.
- 트랜잭션에 인위적인 sleep이나 지연 쿼리를 넣지 않았다. 테스트 환경의 스케줄러는 비활성화했다.

[환경 원본](environment.json) · [분석 JSON](analysis.json) · [실행 방법](../../diagnostics/README-web-resource.md)

## 1. 화면 문제만인지, API 응답도 느린지

각 칸은 소수의 HTTP 진단 요청에서 구한 **TTFB 중앙값**이다. 일반 트래픽의 p95와 혼용하지 않는다.

| 대상 | 부하 전(각 5회) | 입찰 부하 중(각 8회) | 기준선 부하 종료 후(각 5회) |
|---|---:|---:|---:|
| Vue/Vite HTML `/` | 2.91ms | 3.41ms | 4.64ms |
| 프론트 프록시 경유 `/api/posts` | 17.68ms | **2,516.31ms** | 15.47ms |
| 백엔드 직접 `/api/posts` | 16.52ms | **1,229.76ms** | 12.11ms |

기준선 부하 중 프록시 API 표본은 1,540.98~3,277.69ms, 직접 API 표본은 689.29~2,459.75ms였다. 모든 HTTP 진단 요청의 응답 코드는 200이었다.

프록시 API의 TCP 연결 중앙값은 약 0.82ms, TTFB 중앙값은 2,516.31ms, 응답 완료 시간 중앙값은 2,516.60ms였다. 연결을 만들거나 응답 본문을 다운로드하는 시간보다 **첫 응답을 기다리는 시간이 대부분**이었다.

백엔드 직접 요청도 느려졌고 부하를 중단하면 다시 약 12ms로 돌아왔다. 따라서 **브라우저 화면에서만 발생하는 문제로 설명할 수 없고, 입찰 부하에 따라 API 자체가 느려지는 현상이 있다**고 판단했다.

두 API 경로는 순차·다른 시각에 조회했다. 두 중앙값 차이를 Vite 프록시 자체의 고정 오버헤드로 해석하지 않는다. 최초 프록시 요청의 265ms 표본도 원본에 남겼으며 임의로 제외하지 않았다.

[HTTP 요청별 원본](http-timing.jsonl)

## 2. 서버 CPU·메모리·GC 상태

| 항목 | 부하 전 | Redis 적용 전 입찰 부하 구간 |
|---|---:|---:|
| 서버 JVM CPU 중앙값 | 0.58% | **2.67%** |
| 서버 JVM CPU p95(1초 표본) | 1.33% | 7.85% |
| 서버 JVM CPU 최대 | 4.80% | 29.32% |
| JVM 힙 최대 사용량 | 84.73MiB | **203.08MiB / 최대 512MiB** |
| 서버 프로세스 Working Set 최대 | 522.43MiB | 703.95MiB |
| 호스트 가용 메모리 최솟값 | 30.69GiB | 32.56GiB |
| 구간 내 GC 누적 시간 증가 | 1ms | **140ms** |
| 인접 1초 표본 간 GC 시간 증가 최대 | 1ms | 24ms |
| Hikari 대기 스레드 중앙값 | 0 | **190** |

JVM CPU는 `getProcessCpuLoad() × 100`이며 **22개 논리 CPU의 전체 용량**을 기준으로 한 값이다. 100%가 단일 코어 하나의 포화를 뜻하는 지표는 아니다. 따라서 이 값 하나만으로 단일 스레드 병목을 배제하지 않는다. 부하 시작 직후에는 29.32%, 21.66%, 16.46%로 높아졌다가 내려갔으며, CPU가 평소와 같았다고 표현하면 부정확하다.

기준선 부하의 호스트 전체 CPU 중앙값은 32.33%, 최대는 70.41%였다. 로컬의 다른 프로세스 및 Docker의 활동도 포함한다.

`jstat -gcutil`은 기준선 종료 뒤 Full GC 횟수 `FGC=0`을 표시했다. MXBean의 GC 누적 시간은 수집기별 집계이며 **개별 최대 stop-the-world pause**와 같다고 해석하지 않는다. `jstat`의 concurrent GC 집계와 MXBean 누적값 역시 같은 항목이 아니다.

이번 기준선에서 지속적인 CPU 전체 포화, 힙 한도 소진, Full GC 반복을 관측하지 않았다. 다만 이것만으로 모든 자원 문제를 완전히 배제하는 대신 **아래 스레드 덤프로 실제 대기 위치를 확인**했다.

[JVM 원본](jvm.csv) · [Windows 프로세스 원본](windows-process.csv) · [GC 원본](idle-between-gcutil.txt) · [힙 정보](baseline-heap.txt)

## 3. 요청 처리 스레드는 어디에 있었나

동일 실행의 `jcmd Thread.print -l` 덤프에서 분류했다.

| 스레드 상태/호출 경로 | 부하 전 | 기준선 부하 중 |
|---|---:|---:|
| Tomcat HTTP worker 스레드 | 10 | **201** |
| HikariCP 커넥션 획득 대기 | 0 | **190** |
| 위 대기 중 회원 조회 경로 | 0 | 102 |
| 위 대기 중 입찰 트랜잭션 시작 경로 | 0 | 88 |
| MySQL 드라이버의 소켓 응답 대기 경로 | 0 | 10 |

대표적인 커넥션 대기 스택은 다음 형태였다.

```text
ConcurrentBag.borrow
HikariPool.getConnection
HikariDataSource.getConnection
DataSourceTransactionManager.doBegin
... MemberService.getById 또는 AuctionConfirmProcessor.confirmBid ...
```

설정된 Tomcat 최대 worker는 300개다. 덤프에서 201개였으므로 **Tomcat worker가 최대치까지 소진된 상태로 관측되지는 않았다.** 요청 처리 스레드 대부분은 CPU 연산 대신 **DB 커넥션을 빌리는 지점에서 대기**하고 있었다.

기준선 부하 중 Hikari는 대체로 Active 10, Idle 0, Pending 190이었다. HTTP 진단 요청을 추가한 표본에서는 Pending 최대 191이 관측됐다. 이 실행에는 기존 실험의 연속 목록 2 VU를 넣지 않았으므로 앞선 실험의 192와 혼용하지 않는다.

[유휴 덤프](idle-before-threads.txt) · [기준선 덤프](baseline-threads.txt)

## 4. Docker 자원과 DB 락 교차 확인

기준선의 Docker 통계 63개 표본:

- MySQL CPU: Docker 표기 중앙값 51.30%, 최대 71.78%. 메모리는 약 359MiB였다.
- Redis CPU: Docker 표기 중앙값 0.22%, 최대 0.35%. 메모리는 약 7.36MiB였다.
- 두 컨테이너 모두 검사 시 `OOMKilled=false`, `RestartCount=0`이었다.
- Docker CPU의 표기와 JVM의 전체 CPU 용량 기준 퍼센트를 같은 척도로 직접 비교하지 않는다. Docker 메모리의 분모 31.1GiB는 이 환경의 표시값이며 서버 JVM 최대 힙과도 다르다.

별도 관측 연결로 조회한 DB 표본에서도 새 테스트 경매 PK **1**에 `X,REC_NOT_GAP / WAITING` 8개가 있었고, `information_schema.innodb_trx`의 `LOCK WAIT` 상태도 기록했다. 과거 실험의 경매 PK 3과 별개인 새 fixture다.

[Docker 원본](docker-stats.jsonl) · [한도·OOM 상태](docker-limits.txt) · [DB 락·트랜잭션 원본](baseline-db-locks.txt)

## 5. Redis 대조 구간

같은 입찰 200 VU를 Redis 진입 제어 적용 상태에서 90초 실행했다. 추가 HTTP 관측 결과:

- 프록시 목록 API TTFB 중앙값: **74.64ms**.
- 직접 목록 API TTFB 중앙값: **53.74ms**.
- JVM CPU 중앙값: 13.70%, 최대 24.08%. 빠른 409 응답 후 다음 요청이 계속 들어오므로 자원 사용량이 기준선보다 증가할 수 있다.
- 힙 최대 사용량: 205.29MiB / 최대 512MiB.
- Pending 중앙값 47.5, 최대 122. 대기가 완전히 사라지지는 않았다.
- Redis 단계 덤프에서 커넥션 대기 50개 모두 회원 조회 경로였다.

이 실행의 전체 입찰 응답 p95는 기준선 약 5.746초, Redis 약 334ms였으나 기간이 다르고 409 거절이 포함되므로 이 보고서에서는 정식 성능 개선 수치로 사용하지 않는다. 성공 입찰도 기준선 4,852건/120초, Redis 810건/90초로 달라 성공 처리량 증가를 주장하지 않는다.

[Redis 덤프](redis-threads.txt) · [Redis GC](redis-gcutil.txt) · [기준선 요청 요약](baseline-summary.json) · [Redis 요청 요약](redis-summary.json)

## 최종 판단과 검증

이번에 추가로 확인한 사실은 **입찰 부하가 걸리면 API 자체가 지연되고, 그동안 지속적인 CPU·힙·GC 포화보다 커넥션 획득 대기가 두드러진다**는 것이다. 따라서 다음으로 HikariCP 풀 상태와 MySQL 락을 조사하는 흐름에 실측 근거가 생겼다.

당시 사용자가 처음 웹에서 지연을 체감한 상황과, 오늘 추가 수행한 자원 검증은 시점을 구분한다. 기존 200 VU + 목록 2 VU · 60초 성능 실험의 수치와 이번 결과를 섞지 않는다.

테스트 1개 통과. WINNING 단일성·최고가·지갑 보관액 검사의 위반 수 모두 0이었다.
[JUnit 결과](verification-junit.xml) · [정합성 검사](integrity.json).
테스트용 MySQL·Redis 및 Vite 서버·자원 수집 프로세스는 종료했다. 제품 소스와 운영 설정은 수정하지 않았다.

참고: [JDK 17 CPU/MXBean 정의](https://docs.oracle.com/en/java/javase/17/docs/api/jdk.management/com/sun/management/OperatingSystemMXBean.html), [curl write-out](https://everything.curl.dev/usingcurl/verbose/writeout.html).
