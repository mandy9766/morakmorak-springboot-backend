# Codex 스펙 — AuthController 레이어 책임 분리 리팩터링

> 작성일: 2026-05-27
> 유형: 버그 수정 / 아키텍처 정합 (기능 변경 없음)
> 대상 파일: `auth/` 패키지
> 테스트: 기존 22개 테스트 전부 통과 유지 필수

---

## 배경 & 문제

`AuthController`가 현재 `JwtProvider`(인프라)와 `PasswordEncoder`(비즈니스 로직)를 직접 주입받아 아래 규칙을 위반한다.

> **CLAUDE.md §10 컨벤션**: `controller → 요청 매핑 + @Valid + @AuthMember 주입. 로직/try-catch 금지.`

**위반 목록:**

| # | 위치 | 위반 내용 |
|---|------|-----------|
| 1 | `AuthController` 생성자 | `JwtProvider` 직접 주입 (인프라가 컨트롤러에) |
| 2 | `AuthController` 생성자 | `PasswordEncoder` 직접 주입 (비즈니스 로직이 컨트롤러에) |
| 3 | `signup()` | `passwordEncoder.encode()` 호출 — 컨트롤러가 비즈니스 로직 수행 |
| 4 | `createTokenResponse()` | 컨트롤러에 private 비즈니스 메서드 존재 |
| 5 | `toPrincipal()` | 컨트롤러에 private 변환 메서드 존재 |
| 6 | `refresh()` | `BusinessException` throw — 컨트롤러에서 예외 직접 발생 |
| 7 | `refresh()` | `jwtProvider.isRefreshToken()`, `jwtProvider.parse()` 호출 — 인프라 직접 사용 |

---

## 목표 구조

```
AuthController   — authService 단일 의존. 요청 매핑 + @Valid + ResponseEntity 반환만.
AuthService (신규) — JWT 생성·검증, 비밀번호 인코딩, 토큰 응답 조립 담당.
MemberService    — 그대로 유지 (변경 없음).
```

---

## T01 — `AuthService` 신규 생성

**파일:** `src/main/java/com/ssafy/nanum/auth/service/AuthService.java`

**의존성:**
- `MemberService memberService`
- `PasswordEncoder passwordEncoder`
- `JwtProvider jwtProvider`

**메서드 스펙:**

### `signup(String email, String rawPassword, String nickname) → MemberSummaryResponse`
```
1. passwordEncoder.encode(rawPassword) → encodedPassword
2. memberService.create(email, encodedPassword, nickname) → Member
3. return MemberSummaryResponse.from(member)
```

### `login(String email, String rawPassword) → AuthTokenResponse`
```
1. memberService.authenticate(email, rawPassword) → Member  (비밀번호 검증·상태 체크·lastLoginAt 갱신은 MemberService가 이미 처리)
2. return createTokenResponse(member)
```

### `refresh(String refreshToken) → AuthTokenResponse`
```
1. if (!jwtProvider.isRefreshToken(refreshToken)) throw new BusinessException(ErrorCode.UNAUTHORIZED)
2. UserPrincipal principal = jwtProvider.parse(refreshToken)
3. Member member = memberService.getActiveById(principal.memberId())
4. return createTokenResponse(member)
```

### `private createTokenResponse(Member member) → AuthTokenResponse`
```
UserPrincipal principal = toPrincipal(member)
return new AuthTokenResponse(
    jwtProvider.createAccessToken(principal),
    jwtProvider.createRefreshToken(principal),
    MemberSummaryResponse.from(member)
)
```

### `private toPrincipal(Member member) → UserPrincipal`
```
return new UserPrincipal(
    member.getMemberId(),
    member.getEmail(),
    member.getRole().name(),
    member.getStatus().name()
)
```

**어노테이션:** `@Service` (트랜잭션 없음 — 위임 레이어)

---

## T02 — `AuthController` 수정

**파일:** `src/main/java/com/ssafy/nanum/auth/controller/AuthController.java`

**변경 전 의존성:**
```java
private final MemberService memberService;
private final PasswordEncoder passwordEncoder;
private final JwtProvider jwtProvider;
```

**변경 후 의존성:**
```java
private final AuthService authService;
```

**각 메서드 변경:**

```java
// signup
@PostMapping("/auth/signup")
public ResponseEntity<MemberSummaryResponse> signup(@Valid @RequestBody SignupRequest request) {
    MemberSummaryResponse response = authService.signup(request.email(), request.password(), request.nickname());
    return ResponseEntity
        .created(URI.create("/api/members/" + response.memberId()))
        .body(response);
}

// login
@PostMapping("/auth/login")
public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
    return ResponseEntity.ok(authService.login(request.email(), request.password()));
}

// logout — 변경 없음 (authService 불필요)
@PostMapping("/auth/logout")
public ResponseEntity<LogoutResponse> logout() {
    return ResponseEntity.ok(new LogoutResponse("로그아웃되었습니다."));
}

// refresh
@PostMapping("/auth/refresh")
public ResponseEntity<AuthTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
    return ResponseEntity.ok(authService.refresh(request.refreshToken()));
}
```

**제거 대상:**
- `import JwtProvider`, `import PasswordEncoder`, `import BusinessException`, `import UserPrincipal` (더 이상 미사용)
- `private createTokenResponse()` 메서드
- `private toPrincipal()` 메서드

---

## T03 — `AuthControllerTest` 수정

**파일:** `src/test/java/com/ssafy/nanum/auth/controller/AuthControllerTest.java`

**현재 문제:** `AuthController(memberService, passwordEncoder, jwtProvider)` 3개 mock → 리팩터 후 컴파일 오류 발생

**변경 후 구조:**

```java
private AuthService authService;
private AuthController authController;

@BeforeEach
void setUp() {
    authService = Mockito.mock(AuthService.class);
    authController = new AuthController(authService);
}
```

**각 테스트 변환:**

```java
// signupEncodesPasswordAndReturnsSummary
// → authService.signup() mock으로 교체
when(authService.signup("user@example.com", "password123", "user"))
    .thenReturn(new MemberSummaryResponse(
        1L,
        "user@example.com",
        "user",
        null,
        BigDecimal.valueOf(36.5),
        "USER",
        "ACTIVE"
    ));
ResponseEntity<?> response = authController.signup(new SignupRequest(...));
assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
verify(authService).signup("user@example.com", "password123", "user");

// loginRejectsInvalidPassword
// → authService.login() 이 BusinessException throw하도록 mock
when(authService.login("user@example.com", "wrong"))
    .thenThrow(new BusinessException(ErrorCode.INVALID_CREDENTIALS));

// loginRejectsInactiveMember
// → authService.login() 이 MEMBER_NOT_ACTIVE throw하도록 mock

// loginReturnsTokensAndUpdatesLastLoginAt
// → authService.login() 이 AuthTokenResponse 반환하도록 mock
when(authService.login("user@example.com", "password123"))
    .thenReturn(new AuthTokenResponse("access", "refresh", ...));

// refreshRejectsNonRefreshToken
// → authService.refresh() 이 UNAUTHORIZED throw하도록 mock
when(authService.refresh("access-token"))
    .thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

// refreshReissuesAccessToken
// → authService.refresh() 이 AuthTokenResponse 반환하도록 mock
when(authService.refresh("refresh"))
    .thenReturn(new AuthTokenResponse("new-access", "new-refresh", ...));
```

**추가 테스트 (AuthServiceTest.java 신규 — 필수):**
- `AuthService.signup()` → `passwordEncoder.encode()` 호출 확인
- `AuthService.login()` → `memberService.authenticate()` 위임 확인
- `AuthService.refresh()` → 유효하지 않은 refresh token 시 UNAUTHORIZED 검증
- `AuthService.refresh()` → 비활성 회원이면 MEMBER_NOT_ACTIVE 검증
- `AuthService.refresh()` → 유효한 refresh token 시 access/refresh token 재발급 검증

---

## T04 — `MemberSummaryResponse` memberId 필드 확인

`signup()` 리팩터 후 컨트롤러가 `response.memberId()`로 Location URI를 구성한다.

**확인 사항:**
- `MemberSummaryResponse` 에 `memberId()` 메서드(또는 필드)가 있는지 확인
- 없으면 추가 (record 필드 or getter)

```java
// 현재 AuthController의 signup 반환 방식
.created(URI.create("/api/members/" + member.getMemberId()))  // Member 객체에서 직접
// 변경 후 AuthService가 MemberSummaryResponse를 반환하므로
.created(URI.create("/api/members/" + response.memberId()))   // DTO에서 꺼냄
```

---

## 검증 체크리스트 (완료 기준)

```
[ ] ./gradlew build 성공
[ ] ./gradlew test 성공 (기존 22개 테스트 포함 전부 통과)
[ ] AuthController 에 JwtProvider, PasswordEncoder import 없음
[ ] AuthController 에 private 비즈니스 메서드 없음
[ ] AuthService 에 createTokenResponse(), toPrincipal() 존재
[ ] AuthServiceTest 신규 작성 및 통과
[ ] AuthIntegrationTest 변경 없음 (HTTP 레벨 테스트이므로 영향 없음)
```

---

## 주의사항

- **기능 변경 없음** — 입력/출력/에러 코드 모두 동일하게 유지
- `MemberService.create()` 시그니처 변경 금지 — 이미 encoded password를 받는 구조 유지 (AuthIntegrationTest에서 직접 `memberService.create(email, passwordEncoder.encode(...))` 호출하는 패턴 존재)
- `AuthIntegrationTest`는 HTTP 레벨 테스트이므로 내부 구조 변경에 영향받지 않음 — 수정 불필요
