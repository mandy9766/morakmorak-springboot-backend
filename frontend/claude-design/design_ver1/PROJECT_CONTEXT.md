# 경매나눔 — 프로젝트 컨텍스트

> 이 파일은 화면을 새로 만들 때 **항상 먼저 읽는 단일 소스**예요.  
> 디자인 결정, 파일 구조, 공유 컴포넌트, API 컨벤션, 상태값을 누적해서 적어둡니다.  
> 새 화면을 만들 때마다 §"진행 현황"과 필요한 섹션을 업데이트하세요.

---

## 1. 프로덕트 한 줄 정의

나눔·경매 기반 중고거래 플랫폼.
회원이 물건을 **나눔(무상)** 또는 **경매(유상)** 로 등록하고, 채팅으로 거래 상대와 직접 협의 → 만남 → 결제(경매만) → 완료까지 가는 흐름.

> 자세한 기능명세는 `uploads/기능명세서_수정본.md`, ERD는 `uploads/ERD_수정본.md`, 화면 목록은 `uploads/화면정리_나눔경매_중고거래플랫폼.md`.

---

## 2. 기술 스택 (고정)

- **Vue 3** (Composition API, `<script setup lang="ts">`)
- **TypeScript**
- **Pinia** (상태)
- **Vue Router**
- **Wise Design System** (warm caramel 팔레트, `assets/colors_and_type.css`)

새 화면을 만들 때 다른 스택을 쓰지 마세요.

---

## 3. 디자인 원칙 (Wise DS 적용)

> **톤 가이드 (2026-05 업데이트)**: 카드/페이지 배경은 *순백 + 채도 낮춘 크림* 조합으로 선명하게 가져갑니다. 본문 다크는 갈색기를 살짝 줄여 또렷하게. 캐러멜은 브랜드/포커스/CTA 강조에만 사용 — 페이지 전체를 누런 톤으로 깔지 않습니다.

| 항목 | 값 |
|---|---|
| Primary | `var(--color-primary)` `#e8b896` (soft caramel) |
| Primary text | `var(--color-on-primary)` `#2a1a0c` |
| Canvas (카드) | `var(--color-canvas)` `#ffffff` — 순백, 카드/입력 배경 |
| Canvas soft (페이지) | `var(--color-canvas-soft)` `#f5f0e6` — 채도 낮춘 크림 |
| Ink | `var(--color-ink)` `#14110d` — 또렷한 다크 |
| Body text | `var(--color-body)` `#4d4640` — 중립-따뜻 |
| Mute | `var(--color-mute)` `#8f877c` |
| Negative | `var(--color-negative-darkest)` `#8a3838` |
| 보더 (인풋/칩) | `#e0dacc` (auth) / `#e7e1d2` (main) — 회베이지, 누렇지 않게 |
| 카드 radius | `var(--radius-xl)` 24px |
| 인풋 radius | `var(--radius-md)` 12px |
| 버튼 높이 | 52px (primary) / 44px (보조) |
| 본문 폰트 | Inter (디자인 시스템 기본) |
| 디스플레이 폰트 | Inter 900 (Wise Sans 대체) |
| 그림자 | 카드는 **그림자 없음** — surface contrast로 elevation 표현 |
| Border | 인풋 1px solid `#d9d0bf`, focus 시 `var(--color-ink)` + caramel 링 |

**불변 규칙**
- 새 색을 발명하지 마세요. 토큰만 사용.
- 카드에 drop shadow 넣지 마세요.
- 이모지 사용 금지 (단, 개발 컨텍스트 메시지에서는 예외).
- Title Case 금지 — 한국어 자연체 + 영어는 sentence case.

---

## 4. 파일 구조 (현재)

```
경매나눔/
├── PROJECT_CONTEXT.md           ← 이 파일
├── assets/
│   ├── colors_and_type.css      ← Wise DS 토큰 (수정 금지)
│   ├── auth.css                 ← 인증 화면 공통 레이아웃
│   └── main.css                 ← 메인/목록 화면 공통 (카드/탭바/스켈레톤)
├── tweaks-panel.jsx             ← Tweaks UI 스타터 (수정 금지)
├── Login.html / login-app.jsx                 ← S02 로그인
├── Signup.html / signup-app.jsx               ← S03 회원가입
├── Main.html / main-app.jsx /                 ← S01 메인
│   main-components.jsx / main-data.jsx
└── src/                         ← Vue 3 + TS 실제 소스
    ├── types/
    │   ├── auth.ts              ← User, AuthResponse, HttpError, AUTH_ERROR_CODES
    │   └── post.ts              ← Post, TradeType, PostStatus, PageResponse, sort enums + 라벨
    ├── stores/
    │   ├── auth.ts              ← Pinia 인증 스토어
    │   └── postStore.ts         ← Pinia 게시글 스토어 (나눔/경매 독립 섹션 + 찜)
    ├── composables/
    │   ├── useAuth.ts           ← login / logout / registerMember
    │   └── usePost.ts           ← fetchPosts / addFavorite / removeFavorite
    ├── router/
    │   └── index.ts             ← 라우팅 + 인증 가드 (stub 라우트 포함)
    ├── components/
    │   ├── layout/
    │   │   ├── Header.vue       ← 공통 헤더
    │   │   └── BottomTabBar.vue ← 하단 4-탭바 (로그인 가드 포함)
    │   ├── post/
    │   │   ├── PostCard.vue     ← 나눔/경매 공통 카드 + 실시간 카운트다운
    │   │   ├── PostCardSkeleton.vue
    │   │   └── SortTab.vue
    │   └── filter/
    │       ├── SearchBar.vue
    │       └── FilterBar.vue    ← 거래방식 탭 + 카테고리/지역 드롭다운
    └── views/
        ├── LoginView.vue        ← S02
        ├── SignupView.vue       ← S03
        └── MainView.vue         ← S01
```

**HTML 프로토타입은 디자인 시연용**(React + Babel로 인터랙티브하게 동작).  
**`src/` 하위의 Vue/TS 파일이 실제 프로덕션 코드**입니다.

---

## 5. 공유 디자인 컴포넌트

### 5.1 인증 흐름 (`assets/auth.css`)

로그인 / 회원가입 / 비번찾기 등에서 동일하게 쓰는 클래스:

| 클래스 | 용도 |
|---|---|
| `.stage` | 풀스크린 배경 + 카드 중앙 정렬, 캐러멜 디스크 데코 |
| `.auth-card` | 400px max-width 카드 (white / bordered / flat variant) |
| `.brand` / `.brand-mark` / `.brand-name` / `.brand-tagline` | 로고 + 서비스명 영역 |
| `.form` / `.field` / `.field-label` / `.field-input` | 폼 필드 |
| `.field--error` / `.field-error` | 인라인 검증 에러 |
| `.field--has-toggle` / `.eye-btn` | 비밀번호 보기/숨기기 |
| `.field-hint` | 도움말 텍스트 (예: "8자 이상") |
| `.server-error` | 폼 상단 빨간 배너 |
| `.btn-submit` / `.spinner` | Primary 제출 버튼 + 로딩 |
| `.foot-row` / `.foot-link` | 하단 보조 링크 (예: 회원가입 / 로그인 전환) |
| `.success-splash` | 성공 후 풀카드 스플래시 |
| `.toast--top` | 상단 알림 토스트 |

**새 화면에서 이 클래스가 부족하면 `auth.css`에 추가하고, 이 표를 업데이트하세요.**

### 5.2 메인 / 목록 화면 (`assets/main.css`)

| 클래스 | 용도 |
|---|---|
| `.shell` | 480px max-width 폰 프레임 셸 (하단 탭바 공간 80px 포함) |
| `.app-header` / `.app-header__brand` / `.icon-btn` / `.btn-login-mini` | 상단 헤더 |
| `.icon-btn__badge` / `.icon-btn__dot` | 알림 배지 |
| `.search-bar` / `.search-input` / `.search-icon` / `.search-clear` | 검색바 |
| `.type-tabs` / `.type-tabs__btn` | 거래방식 필터 (전체/나눔/경매) |
| `.filter-row` / `.filter-chip` / `.dropdown` / `.dropdown__item` | 카테고리/지역 드롭다운 |
| `.section` / `.section-head` / `.section-title` / `.section-title__count` | 섹션 헤더 |
| `.sort-tabs` / `.sort-tab` | 정렬 탭 |
| `.post-list` / `.post-card` / `.post-card--unavailable` | 게시글 카드 |
| `.post-thumb` / `.post-thumb__status` | 썸네일 + 상태 오버레이 |
| `.b-trade--donation` / `.b-trade--auction` | 거래방식 배지 |
| `.b-status--open/reserved/in-trade/completed/canceled` | 상태 배지 |
| `.price-big` / `.price-sub` | 경매 가격 |
| `.countdown` / `.countdown--urgent` | 실시간 카운트다운 (1시간 미만 urgent) |
| `.post-meta` / `.post-meta__dot` / `.post-stats` | 메타/통계 |
| `.heart-btn` / `.heart-btn--active` / `.heart-btn--pop` | 찜 버튼 + pop 애니 |
| `.load-more` / `.load-more-spinner` | 더보기 버튼 |
| `.empty` / `.errorbox` | 빈 상태 / 에러 상태 |
| `.skel-card` / `.skel--thumb/badge/title/meta/stats` | 스켈레톤 |
| `.bottom-bar` / `.tab-item` / `.tab-item--active` / `.tab-item--accent` | 하단 탭바 (가운데 글쓰기 강조) |
| `.loginwall-backdrop` / `.loginwall` | 로그인 유도 바텀 시트 |

**새 화면에서 이 클래스가 부족하면 `main.css`에 추가하고, 이 표를 업데이트하세요.**

---

## 6. API 컨벤션

베이스 URL: `''` (같은 오리진) — 프록시로 백엔드 연결.

### 응답 포맷
- 성공: `2xx` + JSON body
- 실패: `4xx`/`5xx` + `{ "code": "ERROR_CODE", "message": "사용자 표시용 메시지", "field"?: "email" }`
  - `code`는 SCREAMING_SNAKE_CASE
  - `field`가 있으면 해당 입력 필드에 매핑, 없으면 폼 공통 에러

### 알려진 에러 코드 (확장 중)

| code | HTTP | 의미 | 매핑 위치 |
|---|---|---|---|
| `INVALID_CREDENTIALS` | 401 | 이메일/비밀번호 불일치 | 폼 공통 |
| `EMAIL_DUPLICATED` | 409 | 이메일 중복 | `email` 필드 |
| `NICKNAME_DUPLICATED` | 409 | 닉네임 중복 | `nickname` 필드 |
| `FAVORITE_FAILED` / `UNFAVORITE_FAILED` | 5xx | 찜 처리 실패 | 토스트 (낙관적 업데이트 롤백) |

### 인증
- 로그인 성공 시 `{ token, user }` 반환 → `localStorage` + Pinia 스토어에 저장
- 후속 요청은 쿠키 기반 세션 또는 `Authorization: Bearer <token>` (서버 결정 따라 `useAuth`에서 처리)
- 현재 `fetch(..., { credentials: 'include' })`로 쿠키 동행

---

## 7. 공통 검증 규칙

| 필드 | 규칙 |
|---|---|
| 이메일 | 빈값 X · `^[^\s@]+@[^\s@]+\.[^\s@]+$` |
| 비밀번호 (로그인) | 빈값 X |
| 비밀번호 (가입) | 빈값 X · 8자 이상 |
| 비밀번호 확인 | 빈값 X · 비밀번호와 일치 |
| 닉네임 | 빈값 X · 2자 이상 50자 이하 |

검증 트리거: **필드 blur 시 인라인 에러** + **제출 시 전체 재검사**.

검증 함수는 화면별로 가지 말고, **`src/composables/useAuthValidation.ts`** 같이 따로 모으는 게 좋습니다 (다음 화면에서 추출 예정).

---

## 8. 상태 관리 컨벤션

- 인증 상태: `useAuthStore` (Pinia) → `{ token, user }`
- 폼 상태: 컴포넌트 로컬 `reactive`/`ref`
- API 호출 상태: composable이 `loading`/`error` ref를 반환

라우터 가드:
- `meta.guestOnly: true` → 로그인된 사용자가 접근 시 메인으로 리다이렉트
- `meta.requiresAuth: true` → 비로그인 사용자가 접근 시 로그인으로 리다이렉트

---

## 9. 상태값 정의 (서버 enum 그대로)

전체 정의는 `uploads/기능명세서_수정본.md` §5 참조. 자주 쓰는 것만 발췌:

- **Post**: `OPEN` · `RESERVED` · `IN_TRADE` · `COMPLETED` · `CANCELED` · `HIDDEN` · `DELETED`
- **Auction**: `OPEN` · `RESERVED` · `IN_TRADE` · `SOLD` · `FAILED` · `CANCELED`
- **Trade**: `CREATED` · `IN_TRADE` · `PAYMENT_READY` · `COMPLETED` · `CANCELED`
- **Payment**: `READY` · `PAID` · `FAILED` · `CANCELED`
- **Member**: `ACTIVE` · `SUSPENDED` · `WITHDRAWN`

UI에서 이 enum을 노출할 때는 한국어 라벨로 변환 (라벨 매핑은 다음 화면에서 `src/lib/status.ts` 만들 예정).

---

## 10. Tweaks 패널 컨벤션

각 프로토타입 HTML에는 우상단 Tweaks 토글이 있어요. 공통으로 노출하는 항목:

- **서비스명** — "나눔마켓" / "경매나눔" / "나눔터" (현재 default: **"나눔터"**)
- **로고 스타일** — "마크+텍스트" / "워드마크" (현재 default: **"워드마크"**)
- **카드 스타일** — "흰 카드" / "보더" / "미니멀"
- **강제 상태** — 화면별로 다름 (기본/검증에러/서버에러/로딩/성공 등)

새 화면을 만들 때 위 4개는 그대로 두고, 화면 고유의 tweak을 추가합니다.

---

## 11. 진행 현황

| 화면 ID | 화면명 | 상태 | 파일 |
|---|---|---|---|
| S02 | 로그인 | ✅ 완료 | `Login.html`, `src/views/LoginView.vue` |
| S03 | 회원가입 | ✅ 완료 | `Signup.html`, `src/views/SignupView.vue` |
| S01 | 메인/홈 | ✅ 완료 | `Main.html`, `src/views/MainView.vue` (+ Header, BottomTabBar, PostCard, FilterBar, …) |
| S04 | 게시글 목록 | ⚙️ 메인에 통합됨 (분리 필요 시 작업) | — |
| S05 | 게시글 상세 | ⏳ 대기 | — |
| S08~S10 | 게시글 등록 (분기/나눔/경매) | ⏳ 대기 | — |
| S19~S20 | 채팅 | ⏳ 대기 | — |
| S29 | 마이페이지 | ⏳ 대기 | — |
| … | … | … | — |

새 화면이 끝날 때마다 이 표를 업데이트하세요.

---

## 12. 새 화면을 만들 때 체크리스트

1. **이 파일을 먼저 읽었는가**
2. 화면 ID(S번호)를 확인하고 §11에 행 추가
3. `assets/colors_and_type.css` 토큰만 사용 (새 색 금지)
4. 공통 레이아웃이 있으면 `assets/auth.css` 같은 공유 CSS에서 끌어오기, 없으면 만들어서 §5에 등록
5. API 에러는 §6의 코드 규약을 따르고, 새 code는 §6 표에 추가
6. 라우터에 `meta.guestOnly` / `meta.requiresAuth` 적절히 지정
7. HTML 프로토타입(`X.html` + `x-app.jsx`)과 Vue 소스(`src/views/XView.vue`)를 함께 만들기
8. Tweaks 패널에 §10 공통 4개 + 화면 고유 tweak 추가
9. `done` → `fork_verifier_agent` 로 마무리
