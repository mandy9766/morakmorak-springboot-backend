# Sprint Spec — 나눔 신청 시 신청 메시지 작성

> 입력: Codex 구현용. 출력: 나눔(무상) 게시글에 신청할 때 신청자가 **간단한 메시지**(예: "제가 꼭 필요해요, 깨끗이 쓸게요")를
> 함께 작성해 보낼 수 있게 한다. 작성자(provider)는 신청자 대기열에서 각 신청자의 메시지를 보고 선택에 참고한다.
>
> 범위: donation 도메인 + 프론트 신청/대기열 화면. 결제·경매·트랜잭션 경계 변경 없음.

생성: 2026-06-22 / 도메인: donation(핵심 — 전술 DDD) / 신규 마이그레이션: **V9**

---

## 0. 배경 (as-built 확인 결과)

| 항목 | 현재 상태 |
|---|---|
| 신청 엔드포인트 | `POST /api/posts/{postId}/share-applications` → `DonationController.apply(memberId, postId)` — **요청 바디 없음** |
| 신청 서비스 | `DonationService.apply(postId, memberId)` → `DonationBoard.apply(memberId, ownerId)` → `DonationCandidate.apply(postId, memberId)` |
| 후보 도메인 | `donation/domain/DonationCandidate.java` — 메시지 필드 없음 |
| 후보 테이블 | `donation_candidate` (V1) — `candidate_id, post_id, member_id, status, created_at, updated_at, selected_at, canceled_at`. **message 컬럼 없음** |
| INSERT | `DonationCandidateMapper.xml` `insert` — `post_id, member_id, status`만 INSERT |
| 후보 ResultMap | `DonationCandidateResultMap` + `CandidateColumns` sql 조각 (DonationCandidateMapper.xml) |
| 대기열 조회 | `DonationService.getWaitingApplicants` → `donationRepository.listWaitingByPost` → `List<ShareApplicantResponse>` (신청자 프로필 IN 조회로 보강) |
| 대기열 응답 DTO | `ShareApplicantResponse(applicationId, memberId, nickname, profileImageUrl, temperature, appliedAt)` — **message 없음** |
| 내 신청 조회 | `MyDonationController.listMyApplications` → `DonationQueryMapper.listByApplicant` → `MyDonationResponse` |
| 프론트 신청 화면 | `frontend/app/src/views/ApplyDonationView.vue` — `submit()` → `donation.apply(postId)` 호출. **메시지 입력란 없음** |
| 프론트 신청 composable | `frontend/app/src/composables/useDonation.ts` `apply(postId)` → `POST .../share-applications` (바디 없음) |
| 프론트 대기열 화면 | `ApplicantsView.vue` (신청자 목록 표시) |

---

## 1. 설계 결정 (확정)

| 항목 | 결정 | 근거 |
|---|---|---|
| 메시지 필수 여부 | **선택(nullable, 빈 문자열/미입력 허용)** | "간단하게" 보내는 보조 정보. 신청 자체를 막지 않음 |
| 최대 길이 | **300자** (`VARCHAR(300)`, `@Size(max=300)`) | 단문 메시지. CHECK 제약 대신 앱 레벨 검증 |
| 빈 문자열 처리 | 서비스에서 `trim` 후 빈 문자열이면 **NULL 저장** | 의미 없는 공백 신청 메시지 정규화 |
| 노출 대상 | 작성자(대기열 조회 `getWaitingApplicants`)에게만 메시지 노출 + 신청자 본인 "내 신청"에 표시 | 메시지는 작성자 선택 참고용 + 본인 확인용 |
| 신규 ErrorCode | **불필요** | 길이 검증은 `@Valid` → `GlobalExceptionHandler`가 `{code,message,field}`로 처리 |

> 새 외부 라이브러리·스키마 파괴 변경 없음(ADD COLUMN nullable만). 에스컬레이션 대상 아님.

---

## 태스크

### T1. 마이그레이션 — `donation_candidate.message` 컬럼 추가
- 신규 파일: `src/main/resources/db/migration/V9__add_donation_candidate_message.sql`
- 내용:
  ```sql
  ALTER TABLE donation_candidate
      ADD COLUMN message VARCHAR(300) NULL AFTER member_id;
  ```
- 파괴적 변경 아님(nullable ADD). 기존 행은 NULL.

### T2. 도메인 — `DonationCandidate`에 message 필드
- 파일: `donation/domain/DonationCandidate.java`
- 추가:
  - 필드 `private String message;`
  - 정적 팩토리 `apply(Long postId, Long memberId)` → **`apply(Long postId, Long memberId, String message)`**로 시그니처 확장, `candidate.message = message;` 세팅
  - `getMessage()` / `setMessage(String)` (MyBatis ResultMap 매핑용 — 기존 setter 컨벤션 유지)
- 상태 전이 로직(select/reject/cancel)은 **변경 없음**.

### T3. 애그리거트 루트 — `DonationBoard.apply` 메시지 전달
- 파일: `donation/domain/DonationBoard.java`
- `apply(Long memberId, Long ownerId)` → **`apply(Long memberId, Long ownerId, String message)`**
  - 기존 self-apply 금지(R: `DONATION_SELF_APPLY_FORBIDDEN`)·중복 신청(R02: `DONATION_ALREADY_APPLIED`) 검증 **그대로 유지**
  - `DonationCandidate.apply(postId, memberId, message)` 호출로 변경
  - `CandidateApplied` 이벤트 발행 로직 변경 없음(메시지는 이벤트에 넣지 않음 — 알림 페이로드 확장 불필요)

### T4. 요청 DTO — `ShareApplicationRequest` 신규
- 신규 파일: `donation/dto/ShareApplicationRequest.java`
  ```java
  public record ShareApplicationRequest(
      @Size(max = 300, message = "신청 메시지는 300자 이하여야 합니다.") String message
  ) {}
  ```
- `jakarta.validation.constraints.Size` 사용.

### T5. 컨트롤러 — 신청 바디 수신
- 파일: `donation/controller/DonationController.java` `apply`
- 변경:
  ```java
  @PostMapping("/share-applications")
  public ResponseEntity<ShareApplicationResponse> apply(
      @AuthMember Long memberId,
      @PathVariable Long postId,
      @RequestBody(required = false) @Valid ShareApplicationRequest request
  ) {
      String message = request == null ? null : request.message();
      Long applicationId = donationService.apply(postId, memberId, message);
      ...
  }
  ```
- `required = false` — 바디 없이 신청해도 동작(하위 호환). try/catch 금지(§10).

### T6. 서비스 — `DonationService.apply` 메시지 정규화·전달
- 파일: `donation/application/DonationService.java`
- `apply(Long postId, Long memberId)` → **`apply(Long postId, Long memberId, String message)`**
  - 진입부에서 정규화: `String normalized = (message == null || message.isBlank()) ? null : message.trim();`
  - `board.apply(memberId, post.getMemberId(), normalized)` 호출
  - 나머지(`validateDonationOpen`, `save`, `DuplicateKeyException`→`DONATION_ALREADY_APPLIED`, `publishEvents`) **변경 없음**. 트랜잭션 경계 그대로.

### T7. INSERT 매퍼 — message 저장
- 파일: `src/main/resources/mapper/donation/DonationCandidateMapper.xml`
- `insert`에 `message` 컬럼 추가:
  ```xml
  INSERT INTO donation_candidate (post_id, member_id, message, status)
  VALUES (#{postId}, #{memberId}, #{message}, #{status})
  ```
- `DonationCandidateResultMap`에 `<result property="message" column="message"/>` 추가
- `CandidateColumns` sql 조각에 `message` 컬럼 추가(`listByPost`/`listWaitingByPost` 등이 message를 함께 로드하도록).

### T8. 대기열 응답 — `ShareApplicantResponse`에 message 노출
- 파일: `donation/dto/ShareApplicantResponse.java`
  - record에 `String message` 필드 추가 (예: `applicationId, memberId, nickname, profileImageUrl, temperature, message, appliedAt`)
- 파일: `donation/application/DonationService.getWaitingApplicants`
  - 응답 생성 시 `candidate.getMessage()`를 매핑. (T7로 `listWaitingByPost`가 message를 채워 들어오므로 추가 쿼리 불필요.)

### T9. (선택) 내 신청 조회에 message 표시
- 파일: `donation/dto/MyDonationResponse.java` + `src/main/resources/mapper/donation/DonationQueryMapper.xml` `MyDonationResultMap`/`listByApplicant`
  - `MyDonationResponse`에 `String message` 추가, `listByApplicant` SELECT에 `dc.message` 추가, ResultMap 매핑 추가.
- 신청자 본인이 자기가 보낸 메시지를 마이페이지에서 확인 가능하게 한다. (작성자 노출이 핵심이면 후순위 가능 — 그래도 같은 PR에서 처리 권장.)

### T10. 프론트 — 신청 화면 메시지 입력
- 파일: `frontend/app/src/composables/useDonation.ts`
  - `apply(postId: number, message?: string)`로 시그니처 확장
  - fetch에 바디 추가:
    ```ts
    const res = await fetch(`/api/posts/${postId}/share-applications`, {
      method: 'POST',
      headers: { ...authHeaders(), 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: message ?? null }),
    })
    ```
    (기존 헤더/인증 패턴은 파일 내 다른 호출과 동일하게 맞출 것.)
- 파일: `frontend/app/src/views/ApplyDonationView.vue`
  - 메시지 `textarea` 추가: `v-model="message"`, `maxlength="300"`, placeholder "판매자에게 전할 한마디 (선택)", 잔여 글자수 표시(예: `{{ message.length }}/300`)
  - `submit()`에서 `donation.apply(postId.value, message.value)` 호출
  - Wise DS(warm caramel) 토큰 사용, 새 색상 토큰 발명 금지(§3 프론트 규칙)
- 파일: `frontend/app/src/types/donation.ts`
  - `ShareApplicantResponse` 타입에 `message: string | null` 추가. (필요 시 신청 요청 타입도 추가.)

### T11. 프론트 — 대기열에서 메시지 표시
- 파일: `ApplicantsView.vue` (신청자 목록)
  - 각 신청자 카드에 `message`가 있으면 표시(없으면 영역 숨김). 길이 길면 말줄임 또는 줄바꿈 처리.
- (T9 적용 시) `MyDonationsView.vue`에 본인 메시지 표시 — 후순위.

---

## 영향 받지 않는 것 (회귀 주의)
- 신청자 **선택**(`select`)·**나눔 완료**(`complete`)·**취소 재오픈**(`DonationCancellationService`) 로직: 변경 없음.
- `uk_donation_candidate (post_id, member_id)` 중복 신청 제약: 그대로. 메시지는 unique 키와 무관.
- 알림/이벤트(`CandidateApplied`): 페이로드 변경 없음.
- 단일 트랜잭션 선택 시퀀스(CLAUDE.md §7): 영향 없음.

## DoD 체크 (완료 선언 전)
```
[ ] F(나눔 신청) 흐름이 메시지 유무 모두에서 정상 동작 (바디 없는 기존 클라이언트 호환)
[ ] @Size(300) 초과 시 { code, message, field:"message" } 400 응답 (GlobalExceptionHandler 경유)
[ ] message=공백만 입력 시 NULL로 저장 (서비스 정규화)
[ ] 작성자 대기열 조회에 각 신청자 message 노출, 비작성자 호출은 기존대로 FORBIDDEN
[ ] V9 마이그레이션 flywayInfo에 반영, 기존 행 message NULL
[ ] 응답 DTO에 민감정보 없음 (§11)
[ ] DonationServiceTest: 메시지 저장/정규화/길이초과(컨트롤러 검증) 케이스 추가 (Testcontainers, H2 금지)
[ ] docs/code-graph.md donation 앵커: 신청 엔드포인트 요청 DTO(ShareApplicationRequest)·응답 message 필드 갱신
[ ] 체크리스트 짝 파일 동기화 (docs/구현_체크리스트.md ↔ docs_taesun/구현_체크리스트_최태선.md / 프론트 짝 파일)
```

## 테스트 시나리오
1. 메시지와 함께 신청 → 201, 대기열 조회 시 해당 메시지 노출.
2. 메시지 없이(바디 생략) 신청 → 201, message NULL.
3. 301자 신청 → 400 `{ field: "message" }`.
4. 공백("   ") 신청 → 201, message NULL.
5. 동일 회원 재신청 → 기존대로 `DONATION_ALREADY_APPLIED`(메시지와 무관).
6. 본인 게시글 신청 → 기존대로 `DONATION_SELF_APPLY_FORBIDDEN`.
