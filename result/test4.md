# 경매 마감 벤치마크 - test4

## 측정 환경
- 모드: 병렬 (parallel, threads=6)
- 스레드 수: 6
- 앱 논리 코어: 8
- DB: Testcontainers MySQL 8.4
- HikariCP maximum-pool-size: 10
- 측정 시각: 2026-06-23T15:47:02.693253700

## 결과 (단위: ms, 워밍업 제외 3회 -> 중앙값)
| N | run1 | run2 | run3 | median |
|---:|---:|---:|---:|---:|
| 100 | 748 | 770 | 816 | 770 |
| 1000 | 5818 | 5754 | 5969 | 5818 |
| 2000 | 11894 | 11997 | 12123 | 11997 |

## 메모
- 스케줄러 메서드는 직접 호출하지 않고, findOpenEndedBefore 결과를 타이머 밖에서 잡은 뒤 AuctionCloseRunner.drain(ids, threads)만 측정했다.
- 각 측정 전 새 OPEN 경매를 재시드해 멱등 처리로 인한 0건 측정을 피했다.
- seller/buyer 풀을 round-robin으로 배정해 단일 회원 row에만 FK 참조가 몰리지 않게 했다.
