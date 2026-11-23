# HikariCP 기본 DEBUG 로그로 풀 포화 확인

프로젝트 런타임 의존성을 확인한 결과 HikariCP 버전은 **7.0.2**다.
이 버전의 기본 housekeeper 주기는 30초이며, DEBUG 상태에서 풀 통계를 출력한다.
로그 형식은 예전 버전의 예시와 조금 다르다.

## 직접 확인하는 방법

로컬에서 사용하는 application YAML에 다음 설정을 추가하고 백엔드를 재시작한다.
이미 `logging` 설정이 있으면 기존 항목에 병합한다.

```yaml
logging:
  level:
    com.zaxxer.hikari: DEBUG
```

입찰 부하를 1~2분 유지하면서 IDE 콘솔 또는 애플리케이션 로그에서 `Pool stats`를 찾는다.
이 주기를 조정하려고 Hikari의 내부 housekeeper 속성을 변경하지 않는다.

7.0.2에서는 다음과 같은 형식이다.

```text
bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=192)
```

- `total=10/10`: 생성된 커넥션 10개 / 설정된 최대 10개.
- `idle=0/10`: 현재 유휴 0개 / 설정된 minimumIdle 10개.
- `active=10`: 애플리케이션이 빌려 사용 중인 커넥션 10개.
- `waiting=192`: 커넥션 획득을 기다리는 스레드 192개.

최대치까지 사용 중이고 유휴가 없으며 waiting이 양수인 상태가 반복되는지 확인한다.
풀 통계는 순간값이고 각 카운터도 순차적으로 읽는다. 이 로그만으로 정확한 최대 대기 수나
모든 순간의 포화 지속시간을 알 수는 없다. `waiting=0` 한 줄만으로 대기가 없었다고 판단하지 않는다.

풀 포화를 확인한 시각에 MySQL의 `performance_schema.data_locks`, `data_lock_waits`,
`SHOW FULL PROCESSLIST`를 확인해 연결을 점유한 원인을 조사한다.
DEBUG 로그 자체는 어떤 SQL/트랜잭션이 원인인지 알려주지 않는다.

분석 후에는 설정을 제거하거나 `INFO`로 되돌린다. 이번 검증은 실행 프로세스의 환경변수로만
DEBUG를 켰으므로 제품 소스나 기본 로깅 설정을 수정하지 않았다.

## 이번 검증을 다시 실행

프로젝트 루트 `nanum`에서 실행한다. 기존 HTTP 진단 하네스를 사용해 테스트용 MySQL·Redis를 생성하며,
HikariCP 자체 DEBUG 로그를 별도 파일에 남긴다. baseline은 Redis advisor만 제거하고 Redis 단계는 복원한다.

```powershell
$env:NANUM_BID_DIAGNOSTIC = 'true'
$env:BID_DIAGNOSTIC_VUS = '200'
$env:BID_DIAGNOSTIC_SECONDS = '60'
$env:BID_DIAGNOSTIC_REPEATS = '1'
$env:LOGGING_LEVEL_COM_ZAXXER_HIKARI = 'DEBUG'
$env:LOGGING_FILE_NAME = Join-Path (Get-Location).Path 'result/hikari-debug-verification/application.log'
.\gradlew.bat test --tests '*AuctionBidPoolDiagnosticTest' --console=plain --rerun-tasks
```

이 환경변수 설정은 YAML의 `logging.level.com.zaxxer.hikari: DEBUG`와 같은 로깅 수준을 적용한다.
기존 CSV 수집도 병행하지만, 아래 파일의 `Pool stats`는 HikariCP 자체가 출력한 로그다.

```powershell
Select-String -Path 'result/hikari-debug-verification/application.log' -Pattern 'Pool stats'
```

실험 후 같은 PowerShell 창을 계속 사용한다면 로깅 오버라이드를 해제한다.

```powershell
Remove-Item Env:LOGGING_LEVEL_COM_ZAXXER_HIKARI
Remove-Item Env:LOGGING_FILE_NAME
Remove-Item Env:NANUM_BID_DIAGNOSTIC
Remove-Item Env:BID_DIAGNOSTIC_VUS
Remove-Item Env:BID_DIAGNOSTIC_SECONDS
Remove-Item Env:BID_DIAGNOSTIC_REPEATS
```

## 확인된 원시 로그

다음 두 줄은 실제 애플리케이션 로그에서 발췌한 시각과 본문이다.
원본은 [현재 로그](application.log)와 [자동 회전된 이전 로그](application.log.2026-10-28.0.gz)에 보존했다.
풀 상태 줄만 모은 [pool-stats.log](pool-stats.log)에서도 바로 확인할 수 있다.

```text
2026-10-28T12:59:27.964+09:00 bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=192)
2026-10-28T12:59:57.965+09:00 bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=192)
```

따라서 이번에는 직접 읽은 MXBean 값 외에도 **HikariCP 기본 DEBUG 로그에서 반복되는 풀 포화**를 확인했다.
두 시점 사이의 모든 순간을 이 두 로그만으로 증명하는 것은 아니다.

동일 실행의 Redis 적용 구간에서는 아래 로그가 관측됐다. 이 두 값 역시 표본이며 최대값이 아니다.

```text
2026-10-28T13:00:27.968+09:00 bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=30)
2026-10-28T13:00:57.987+09:00 bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=26)
```

DEBUG 재검증은 200 VU·60초를 적용 전후 각 1회 수행했다. 테스트와 데이터 정합성 검사는 통과했다.
[검증 결과](verification.json) · [동일 실행 요약](../bid-pool-20261028-125905/summary.json) · [정합성 검사](../bid-pool-20261028-125905/integrity.json).
첫 포화 DEBUG 로그 이후 시각의 [MySQL 락·PROCESSLIST 표본](mysql-after-debug.json)도 별도로 발췌했다.
기존 자동 DB 관측과 CSV 수집은 병행했으며, 이번 실행의 DB 관측 시작 조건은 기존 MXBean 감지 조건이다.
따라서 전체 DB 수집이 DEBUG 로그 감지에 의해서만 시작됐다고 주장하지 않는다.

이 실행은 기존 30초·3회 실험과 별개이며 성능 수치를 섞어 사용하지 않는다.

공식 근거: [HikariCP 7.0.2 소스](https://github.com/brettwooldridge/HikariCP/blob/HikariCP-7.0.2/src/main/java/com/zaxxer/hikari/pool/HikariPool.java).
