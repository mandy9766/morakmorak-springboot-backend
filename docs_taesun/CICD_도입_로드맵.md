# CI/CD 도입 로드맵 (포폴 어필용 · 동시성 회귀 게이트 중심)

> 목적: 데드락/동시성 회귀 테스트를 **CI에서 자동 검증하는 게이트**로 만들어, 포트폴리오 스토리를
> "회귀 테스트로 박제 → CI/CD로 자동 차단"까지 완성한다.
> 전략: **테스트 자동화(CI)를 먼저 완성**하고, 배포(CD)는 그 다음. 각 Phase는 독립적으로 가치가 있어 중간에 멈춰도 어필 가능.
> 대상 레포: 나눔터 (Gradle · Java 17 · Spring Boot 4 · MySQL 8 · Flyway · Testcontainers · 원격 = GitLab)

---

## ⭐ 핵심 어필 자산 (이미 보유)
- `WalletConcurrencyTest` — 데드락 Before 1 / After 0 단언 (Testcontainers MySQL, `CountDownLatch` 결정적 재현)
- `AuctionCloseRunnerIntegrationTest` — 마감 병렬화 정합성(전건 마감·무중복·단일성) 단언
- `WalletChargeIntegrationTest` 등 통합 테스트
→ 이미 "회귀를 잡는 테스트"는 있다. **남은 건 이걸 자동으로 상시 실행되게 만드는 것.**

---

## Phase 0 — 선행 조건 점검 (구현 전 반드시)
| 항목 | 확인할 것 | 비고 |
|---|---|---|
| **CI 러너** | SSAFY GitLab에 **Docker 가능한 러너**가 있는가 | ⚠️ 최대 관문. Testcontainers는 Docker 필수. shared runner가 dind 지원하는지 / 자체 러너 등록 필요한지 |
| 로컬 안정성 | `./gradlew test`가 로컬에서 100% 통과·재현되는가 | flaky 있으면 CI 가기 전에 제거 |
| 테스트 분류 | 빠른 단위 vs 무거운 통합(Testcontainers)을 구분할 수 있는가 | JUnit5 `@Tag("integration")` 등 |
| 빌드 시간 | 전체 테스트 1회 소요 시간 측정 | 파이프라인 시간 예산의 기준 |

**산출물:** "러너에 Docker 됨/안 됨" 결론 (이게 Phase 2 방식 결정)

---

## Phase 1 — 기본 CI (build + 빠른 테스트)
**목표:** 푸시하면 자동으로 빌드 + 단위 테스트가 도는 최소 파이프라인.

- `.gitlab-ci.yml` 작성: `build` → `test:unit` 스테이지
- Gradle + JDK17 이미지, Gradle 캐시(`.gradle/`) 적용으로 속도 확보
- Testcontainers가 **필요 없는** 테스트만 먼저 실행 (빠른 피드백)
- JUnit 결과 리포트(`build/test-results/test/*.xml`)를 아티팩트로 수집

**어필:** "푸시마다 자동 빌드·테스트" — CI의 기본기.
**의존성:** Phase 0의 러너 확인.

---

## Phase 2 — Testcontainers 통합 테스트 자동화 ⭐ (핵심)
**목표:** 데드락·마감 정합성 테스트를 **실제 MySQL(Testcontainers)** 위에서 CI가 자동 실행.

- `test:integration` 스테이지 추가 (Docker 필요)
- 러너 방식에 따라:
  - shared runner면 **`docker:dind` 서비스** + `DOCKER_HOST`/`DOCKER_TLS_CERTDIR` 설정
  - 자체 러너면 docker socket 마운트 방식
- Testcontainers ↔ dind 연동 변수 (`TESTCONTAINERS_HOST_OVERRIDE`, Ryuk 비활성 옵션 등) 점검
- `WalletConcurrencyTest`, `AuctionCloseRunnerIntegrationTest` 가 CI에서 초록 확인

**어필 (여기가 메인):** "운영과 같은 MySQL InnoDB에서 **데드락 회귀를 머지마다 자동 검증**." 동시성 디버깅 + 테스트 + 자동화가 한 줄로.
**의존성:** Phase 1.

---

## Phase 3 — 게이트화 + 가시성 (진짜 '회귀 차단'으로)
**목표:** 테스트가 깨지면 **머지가 막히게** 만들어 회귀를 구조적으로 봉쇄.

- 보호 브랜치(`master`/`develop`) + **"파이프라인 통과해야 머지" 설정**
- MR 파이프라인 트리거 (MR 올리면 자동 실행)
- JUnit XML → **GitLab MR 테스트 위젯**에 결과 표시
- (선택) JaCoCo 커버리지 → MR 커버리지 뱃지

**어필:** "테스트를 짠 것"을 넘어 "**재발 시 머지 자체가 막히는 자동 게이트**"로. 성숙도 신호.
**의존성:** Phase 2.

---

## Phase 4 — 빠른/느린 분리 + 최적화
**목표:** 무거운 동시성·Testcontainers 테스트로 매 커밋이 느려지지 않게.

- 테스트 태깅: 단위(매 푸시) vs 통합·동시성(MR/머지 or **야간 스케줄**)
- Gradle test 필터 (`-PincludeTags=integration` 등) + 잡 분리/병렬화
- Gradle 빌드 캐시·의존성 캐시 튜닝, 파이프라인 시간 예산 관리

**어필:** "빠른 피드백과 깊은 검증을 분리 설계" — 실무 감각.
**의존성:** Phase 2~3.

---

## Phase 5 — CD (배포 자동화) · 선택
**목표:** 풀 CICD. 통과한 빌드를 자동으로 패키징·배포.

- `package` 스테이지: `bootJar` 또는 **Docker 이미지 빌드 → 레지스트리 푸시**
- `deploy:staging` 스테이지 (수동 승인 게이트로 시작)
- **시크릿 관리**: `JWT_SECRET`, `TOSS_SECRET_KEY`, DB 자격증명을 **GitLab CI 변수(Masked/Protected)** 로 — 코드 하드코딩 금지
- Flyway 마이그레이션 적용 순서 확인

**어필:** "테스트 통과분만 자동 배포" 엔드투엔드 파이프라인.
**의존성:** Phase 1~3. (포폴 목적만이면 Phase 5는 생략 가능 — CI 게이트까지가 핵심)

---

## Phase 6 — 포폴/발표 반영 (페이오프)
**목표:** 초록 파이프라인이 생긴 뒤, 자료를 **사실대로** 업그레이드.

- `포트폴리오_지갑_데드락_개선.html`: "CI에 포함" 표현을 실제 파이프라인 근거와 함께 정식화
- 발표 슬라이드 12 KPI: `회귀 테스트 고정` → **`CI 자동 검증`** 으로 교체 (이때부터 사실)
- 파이프라인 통과 화면/뱃지 캡처를 포폴에 첨부
- 완성 스토리: **로그 추적 → 근본 해결(eager 생성) → 회귀 테스트 → CI 자동 게이트**

**의존성:** Phase 2(최소) 또는 Phase 3 완료 후.

---

## 순서 요약 (의존성 그래프)
```
Phase 0 (러너 확인)
   └─ Phase 1 (build + 단위테스트)
         └─ Phase 2 (Testcontainers 통합테스트) ⭐
               ├─ Phase 3 (머지 게이트 + 가시성)
               │     └─ Phase 4 (빠른/느린 분리·최적화)
               └─ Phase 6 (포폴/발표 반영)  ← Phase 2/3 후 가능
         └─ Phase 5 (CD 배포) · 선택
```

## 최소 코스 (포폴 어필만 목표라면)
**Phase 0 → 1 → 2 → 3 → 6** 까지면 충분.
(Phase 4 최적화·Phase 5 배포는 시간 여유 있을 때.)

---

## .gitlab-ci.yml 스켈레톤 (참고용 — 실제 구현 시 Phase 0 결과로 docker 부분 확정)
```yaml
stages: [build, test, integration]

variables:
  GRADLE_USER_HOME: "$CI_PROJECT_DIR/.gradle"

cache:
  key: gradle-$CI_COMMIT_REF_SLUG
  paths: [.gradle/]

build:
  stage: build
  image: eclipse-temurin:17-jdk
  script: ./gradlew --no-daemon assemble -x test

test:unit:
  stage: test
  image: eclipse-temurin:17-jdk
  script: ./gradlew --no-daemon test -PexcludeTags=integration
  artifacts:
    when: always
    reports:
      junit: build/test-results/test/*.xml

test:integration:        # ⭐ Testcontainers — Phase 2
  stage: integration
  image: eclipse-temurin:17-jdk
  services: [docker:dind]   # 러너가 shared+dind일 때. 자체 러너면 socket 마운트로 대체
  variables:
    DOCKER_HOST: "tcp://docker:2375"
    DOCKER_TLS_CERTDIR: ""
    TESTCONTAINERS_RYUK_DISABLED: "true"
  script: ./gradlew --no-daemon test -PincludeTags=integration
  artifacts:
    when: always
    reports:
      junit: build/test-results/test/*.xml
```
> 위 스켈레톤은 **계획 참고용**이며, 실제 적용은 Phase 0(러너 종류) 확정 후 `build.gradle`의 test 태그 설정과 함께 진행한다. (코드/인프라 변경 → 개발자 모드)
