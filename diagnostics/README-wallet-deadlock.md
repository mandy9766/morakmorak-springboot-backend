# 지갑 S→X 락 승격 데드락 재현·촬영

이 실험은 **반대 방향 지갑 정산**을 두 트랜잭션에서 동시에 수행한다.
경매 HTTP API나 200VU 입찰 테스트가 아니다. 현재 코드와 당시 지갑 설계 기록에 맞춘 로컬 재현이다.

- `baseline`: 테스트 코드로 복원한 과거 SQL 흐름. 두 지갑에 `INSERT IGNORE` 후 구매자 → 판매자 순서로 X락 요청.
- `ordered`: 같은 `INSERT IGNORE` 유지, X락 요청 순서만 회원 번호 오름차순으로 변경.
- `fixed`: 런타임 생성 쿼리 없이 **현재 제품 코드의 `WalletService.settleTrade`를 직접 호출**.

과거 두 변형은 재현용 구현이고, 과거 커밋을 체크아웃해서 실행하는 방식은 아니다.
기존 `WalletConcurrencyTest`, 제품 서비스·Mapper는 수정하지 않는다.

## 성공을 기대한 테스트가 실패하는 장면 재현

### 서버 콘솔과 테스트 콘솔을 분리하는 방식

`nanum` 기준 첫 번째 VS Code 터미널에서:

```powershell
.\diagnostics\start-wallet-deadlock-server.ps1
```

`Legacy settlement reproduction server ready`를 확인한 뒤 두 번째 터미널에서:

```powershell
.\diagnostics\test-wallet-deadlock-server.ps1
```

`WalletSettlementServerTest`가 HTTP로 두 정산을 요청한다. 트랜잭션과 실제 MySQL
데드락은 별도 JVM의 `WalletDeadlockServer`에서 발생하며, 원본 예외는 **첫 번째 서버
터미널**에 기록된다. 서버는 HTTP 500을 반환한 후에도 계속 실행된다. 두 번째 터미널의
테스트는 두 요청 모두 성공해야 한다는 검증에 실패한다.
이 서버는 제거된 INSERT IGNORE와 테스트 전용 동기화를 추가한 **로컬 재현 서버**다.
제품 API, 배포 서버, 과거 원본 실행 로그로 표현하지 않는다. 서버는 127.0.0.1:18082만
사용하며 별도 임시 MySQL에서 실행한다. DBeaver용 DB 포트는 시작 로그에 출력된다.
종료는 서버 터미널에서 Ctrl+C.

### 테스트 JVM에서 바로 재현하는 기존 방식

```powershell
.\diagnostics\reproduce-wallet-settlement.ps1
```

`WalletSettlementDeadlockReproductionTest`는 제거된 `INSERT IGNORE`를 테스트 전용
`LegacyWalletService`에서 복원하고, 같은 트랜잭션으로 현재 정산 메서드에 진입한다.
X락 순서는 이미 오름차순이며, 두 중복 INSERT 완료 시점만 테스트 latch로 맞춘다.
`doesNotThrowAnyException()` 검증은 실제 MySQL 1213 때문에 **실패하는 것이 의도한 결과**다.
정상 테스트 실행에서는 환경변수 조건으로 제외된다. 별도 임시 MySQL을 사용하므로
13308의 기존 촬영 세션과 충돌하지 않는다.

산출물은 `build/wallet-settlement-reproduction-yyyyMMdd-HHmmss`의 원본 예외
`exception.log`, Gradle 출력 `test-console.log`, `mysql-error.txt`, `innodb-status.txt`다.
`build/wallet-settlement-reproduction-current.txt`가 최근 경로를 가리킨다.
이 코드는 새로 만든 재현 테스트이며, 과거 최초 발견 당시의 테스트나 로그가 아니다.

## 데이터와 검증 기준

회원 A·B는 실제 `MemberService.create`로 생성하므로 같은 트랜잭션에서 지갑도 생성된다.
각 지갑에는 실제 충전·보류 메서드로 다음 초기 상태를 만든다.

| 항목 | 회원 A | 회원 B |
|---|---:|---:|
| 사용 가능 포인트 | 90,000 | 90,000 |
| 보류 포인트 | 10,000 | 10,000 |
| 정산 금액 | B에게 1,000 | A에게 1,000 |

모든 실행 전에 최초 SQL 스냅샷을 복원하고 **모든 테이블의 CHECKSUM 일치**를 검사한다.
두 트랜잭션의 구매자·판매자 역할은 서로 반대지만 대상 지갑은 동일하다.
정산 완료 후 포인트 총합 200,000 유지, 음수 잔액 없음, 커밋당 정산 원장 2건을 검증한다.
fixed에서 두 건이 모두 완료되면 두 지갑 모두 사용 가능 91,000 / 보류 9,000이어야 한다.

동시 진입을 맞추는 latch는 **테스트 코드에만** 있다. 공유 락은 실제 중복 `INSERT IGNORE`에서
획득됐는지 관찰하며, 재현을 위해 `SELECT FOR SHARE`나 SQL `SLEEP()`을 넣지 않는다.

## 사전 검증 실행

Docker Desktop과 JDK 17 toolchain이 필요하다. VS Code PowerShell에서 `nanum` 폴더 기준:

```powershell
.\diagnostics\start-wallet-deadlock.ps1 -VerifyOnly -Repeats 3
```

각 모드를 3번씩 실행하고 종료한다. baseline/ordered는 매번 정확히 1213 데드락 1건과
성공 1건, fixed는 성공 2건과 데드락 0건이어야 통과한다. timeout이나 다른 오류를 데드락으로 세지 않는다.
실제 MySQL `information_schema.innodb_metrics`의 `lock_deadlocks` 카운터 증가분도 예외 건수와 일치해야 한다.
원본 예외의 SQLState `40001`, vendor error `1213`, InnoDB 로그의 S 보유·X 대기를 함께 검증한다.

별도 Gradle task `walletDeadlockCapture`를 사용하므로 기존 경매 촬영 task의 테스트 결과 경로와 겹치지 않는다.
기존 제품 `build.gradle`에 task를 추가하지 않고 전용 init script에서 등록한다.

## 촬영용 세션 시작

```powershell
.\diagnostics\start-wallet-deadlock.ps1
```

이 명령은 **현재 VS Code 터미널에서 전경 실행**한다. 실제 테스트 출력과 MySQL 예외가 직접 나온다.
MySQL을 준비한 뒤 `MORAK wallet idle`에서 대기한다. 시작만으로 데드락을 발생시키지는 않는다.
현재 세션 경로는 `build/wallet-deadlock-current.txt`, 산출물은 `build/wallet-deadlock-yyyyMMdd-HHmmss`다.

촬영용 MySQL 연결은 이 실험의 모든 단계와 재시작에서 같은 포트를 사용한다.

| DBeaver 설정 | 값 |
|---|---|
| Host | `127.0.0.1` |
| Port | `13308` |
| Database | `morak` |
| Username | `root` |
| Password | `diagnostic` |

이것은 기존 경매 촬영 DB와 별개의 컨테이너다. 기존 연결의 포트만 혼동하지 않도록 한다.
앱 연결 계정은 `morak`, 관측 연결은 별도의 `root`를 사용한다. DBeaver는 autocommit을 유지한다.

## 세 단계 실행과 일시 정지

별도 터미널에서 실행한다. 첫 터미널은 테스트 로그를 계속 표시한다.

```powershell
.\diagnostics\run-wallet-deadlock.ps1 -Mode baseline -Capture
```

1. `shared-locks`: 두 트랜잭션 모두 기존 두 지갑에 `INSERT IGNORE`를 실행했다. 지갑별 S락 공존을 촬영한다.
2. 다음 명령으로 T1의 X락 요청만 진행한다.

```powershell
.\diagnostics\advance-wallet-deadlock.ps1
```

3. `upgrade-wait`: T1의 X락 요청은 T2의 S락 때문에 기다리고, T2는 테스트의 다음 단계 신호를 기다린다.
   `data_locks`와 `data_lock_waits`에서 실제 보유·대기 관계를 촬영한다.
4. 같은 advance 명령을 한 번 더 실행하면 T2도 X락을 요청한다. MySQL이 데드락을 감지하고 한쪽을 롤백한다.
5. 원본 MySQL 오류를 VS Code에서, `SHOW ENGINE INNODB STATUS`를 DBeaver에서 촬영한다.

단계별 촬영 대기는 최대 5분이다. 멈춘 상태를 방치하지 말고 다음 단계로 진행한다.
진행 명령은 실행을 제어할 뿐 MySQL 상태나 로그 내용을 수정하지 않는다.

락 순서만 통일한 변형도 동일하게 실행·촬영한다.

```powershell
.\diagnostics\run-wallet-deadlock.ps1 -Mode ordered -Capture
```

수정 후 실제 서비스 검증:

```powershell
.\diagnostics\run-wallet-deadlock.ps1 -Mode fixed -Capture
.\diagnostics\advance-wallet-deadlock.ps1
```

fixed는 SQL 실행 직전 `ready`에서 대기한다. advance 후 두 실제 서비스 호출이 동시에 시작된다.
이 단계에는 `shared-locks`와 `upgrade-wait`가 없다.
`-Capture`를 빼면 촬영용 일시 정지 없이 자동으로 완료한다.

## DBeaver 조회

`diagnostics/wallet-deadlock-inspect.sql`을 열어 사용한다.

- `shared-locks`: 같은 두 레코드에 서로 다른 트랜잭션의 S락이 GRANTED인지 확인.
- `upgrade-wait`: S락 보유와 X락 WAITING 및 실제 차단 관계 확인.
- 데드락 후: `SHOW ENGINE INNODB STATUS`의 `LATEST DETECTED DEADLOCK`에서
  두 트랜잭션의 보유 락·대기 락·대상 wallet 레코드·롤백 기록 확인.

수정 후에도 `LATEST DETECTED DEADLOCK`에는 **이전 데드락이 남아 있을 수 있다**.
기록 존재 여부만으로 재발을 판단하지 않는다. 실행 시각·트랜잭션 정보와
`lock_deadlocks`의 해당 실행 전후 증가분, 두 작업의 커밋 결과를 함께 확인한다.

## 산출물

각 실행 폴더에 저장된다.

| 파일 | 내용 |
|---|---|
| `initial-state.json` | 최초 스냅샷과 동일한 체크섬·지갑 잔액 |
| `connections.json` | T1/T2와 실제 MySQL 연결 ID의 대응 |
| `sql-events.jsonl` | 시각별 재현 SQL 및 실제 서비스 호출 기록 |
| `shared-*.json` | S락 획득 직후의 락·대기 관계·연결·트랜잭션 |
| `upgrade-wait-*.json` | 첫 X락 요청이 대기하는 시점의 원본 관측 결과 |
| `T1-error.log` / `T2-error.log` | 오류가 발생한 작업의 원본 예외·스택 |
| `innodb-status.txt` | MySQL이 반환한 전체 InnoDB Status 원문 |
| `latest-deadlock.txt` | 위 원문에서 해당 섹션만 발췌한 내용 |
| `mysql-container.log` | MySQL 컨테이너 원본 로그 |
| `summary.json` | 실제 성공·1213·기타 오류·카운터 증가분·잔액/원장 검증 |

세션 최상위 `summary.json`에는 실행별 결과가 누적된다. 데이터는 Git에서 제외되는 build 아래에만 저장한다.

## 종료

현재 실행이 완료된 뒤 별도 터미널에서 실행한다.

```powershell
.\diagnostics\stop-wallet-deadlock.ps1
```

테스트 프로세스가 정상 종료하면서 자신이 만든 MySQL 컨테이너를 정리한다.
개발 DB와 경매 촬영 DB의 데이터는 수정하지 않는다.
