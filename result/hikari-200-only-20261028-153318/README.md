# 입찰 200 VU만 실행한 HikariCP 재검증

2026-10-28 Asia/Seoul 로컬 재현. 기존 입찰 200 VU + 목록 2 VU 실험과 구분한다.

## 조건

- 본 측정은 입찰 200 VU, 목록 조회 0 VU, 60초, 1회다. 별도 브라우저/API 진단 요청은 보내지 않았다.
- 인증 필터와 실제 HTTP 입찰 API를 실행했다. 부하 발생기는 이 테스트의 Java HTTP 클라이언트다.
- 실제 DB 트랜잭션에 인위적인 지연을 추가하지 않았다. 테스트 스케줄러는 비활성화했다.
- 전용 MySQL 8.4.13 / Redis 7.4.11 Testcontainers를 사용했다. 관측용 root DB 연결은 애플리케이션 풀 밖에 있다.
- Hikari 최대/최소 유휴는 10개, 기본 housekeeper 주기는 변경하지 않고 DEBUG 로그를 수집했다.
- 기존 하네스의 30 VU 워밍업 두 구간은 본 측정에서 제외했다. 하네스는 이후 Redis 적용 구간도 같은 200 VU / 목록 0 VU / 60초로 실행한다.
- 기준선은 Redis AOP advisor만 일시 제거하고 MySQL FOR UPDATE와 실제 입찰 트랜잭션은 유지한다.

## 기준선에서 관측한 원본 로그

```text
2026-10-28T15:34:25.173+09:00 DEBUG 26892 --- [nanum] [bid-diagnostic:housekeeper] com.zaxxer.hikari.pool.HikariPool        : bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=189)
2026-10-28T15:34:55.178+09:00 DEBUG 26892 --- [nanum] [bid-diagnostic:housekeeper] com.zaxxer.hikari.pool.HikariPool        : bid-diagnostic - Pool stats (total=10/10, idle=0/10, active=10, waiting=190)
```

원본은 [application.log](application.log), 풀 상태 줄만 추출한 파일은 [pool-stats.log](pool-stats.log)다.

## 요청 및 풀 표본 검증

- [실행 환경](../bid-pool-20261028-153402/environment.json): `vus=200`, `readerVus=0`.
- [기준선 요약](../bid-pool-20261028-153402/run1-mysql/summary.json): 입찰 3,640건, 목록 조회 0건, 서버 오류 0건, 전송 오류 0건.
- [요청 원본](../bid-pool-20261028-153402/run1-mysql/requests.csv): 모든 행의 kind가 bid이며 list 행이 없다.
- [풀 표본 원본](../bid-pool-20261028-153402/run1-mysql/hikari.csv): 2,567개 표본 중 pending=190인 표본 2,036개, pending>190인 표본 0개, 최대 pending=190.
- [DB 원본](../bid-pool-20261028-153402/run1-mysql/mysql-snapshots.json): 동일 경매 행의 락 대기 최대 9개.
- [검증 집계](verification.json).
- 테스트 실행은 BUILD SUCCESSFUL로 종료했고, [JUnit 결과](junit-result.xml)는 테스트 1개 / 실패 0개 / 오류 0개다. [정합성 검사](../bid-pool-20261028-153402/integrity.json)의 최고 입찰 개수·가격·지갑 보류금·총액 위반 수는 모두 0이다.

## 해석

이 실행에서는 입찰 200 VU만으로 사용 중인 커넥션 10개, 획득 대기 최대 190개가 관측됐다. 이전의 192개는 추가 목록 요청이 있던 실행의 관측값이며 이번 값과 혼용하지 않는다.

모든 VU가 매 순간 커넥션을 요청하는 것은 아니므로 waiting은 189 등으로 변할 수 있다. Hikari 카운터는 순간값이며 순차적으로 읽는다. 200 VU라면 항상 모든 로그에서 active+waiting=200이라고 일반화하지 않는다.
