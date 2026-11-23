# 경매 마감 벤치마크 - test2

## 측정 환경
- 모드: 순차 (sequential baseline)
- 앱 논리 코어: 8
- DB: Testcontainers MySQL 8.4
- HikariCP maximum-pool-size: 10
- 측정 시각: 2026-06-23T14:34:27.144013500

## 결과 (단위: ms, 워밍업 제외 3회 -> 중앙값)
| N | run1 | run2 | run3 | median |
|---:|---:|---:|---:|---:|
| 100 | 3703 | 3702 | 3671 | 3702 |
| 1000 | 33736 | 33483 | 33589 | 33589 |
| 2000 | 65330 | 65765 | 65851 | 65765 |

## 메모
- 스케줄러 메서드는 직접 호출하지 않고, findOpenEndedBefore + closeEndedAuction 순차 드레인을 재현했다.
- 각 측정 전 새 OPEN 경매를 재시드해 멱등 처리로 인한 0건 측정을 피했다.
