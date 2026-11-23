# Sprint FE-Layout-Consistency 스펙 — 전역 셸/크롬 통일감 정렬

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 프론트엔드 전용(`frontend/app/src`). 백엔드/DB 변경 없음.
> 한 줄 요약: 페이지 전환 시 **전체 화면이 좌우로 튀는 현상**(스크롤바 거터 점프)과, 그 뒤에 있는 구조적 원인(`.shell` 전역 중복 정의, 하단 탭바 reserve 불일치, body 배경 일부 뷰만 적용, 헤더 중복 정의)을 정리해 **모든 화면이 같은 폭·같은 위치·같은 배경**을 유지하게 한다. **CSS 중심**, 마크업 변경 최소.

---

## 0. 배경 — 현재 상태 (검증 완료)

앱은 `max-width: 480px; margin: 0 auto` 로 **뷰포트 중앙에 고정된 폰 폭 셸** 구조다. 하단 탭바는 `position: fixed; left: 50%; transform: translateX(-50%)`. 둘 다 **뷰포트 중심 기준으로 매번 재정렬**된다.

### 증상 (사용자 보고)
- 홈·마이페이지: 클릭해도 전체 창이 가만히 있음.
- 채팅·글쓰기끼리: 서로 전환해도 가만히 있음.
- **홈 → 채팅/글쓰기**: 전체 화면이 통째로 좌우로 이동(점프).

### 근본 원인 (RC1 — 보고된 증상)
세로 콘텐츠가 뷰포트보다 길어 **스크롤바가 생기는 페이지**(채팅 목록·글쓰기 등)와 **안 생기는 페이지**(짧은 홈·마이)가 섞여 있다. Windows 기준 세로 스크롤바는 뷰포트 가용 폭을 ~15px 깎는다.

```
스크롤바 없음 → 가용폭 W      → 중앙정렬 셸이 W/2 에 정렬
스크롤바 있음 → 가용폭 W-15  → 중앙정렬 셸이 (W-15)/2 에 정렬  → 셸 전체가 ~7.5px 좌측 이동
```

`margin:0 auto` 셸과 `left:50%` 하단 탭바가 **동시에** 재정렬되므로, 스크롤바 유무가 바뀌는 전환(홈↔채팅)에서만 전체가 튄다. 같은 그룹끼리(홈·마이=둘 다 짧음 / 채팅·글쓰기=둘 다 김) 안 튀는 것과 일치한다.

### 구조적 원인 (검증 중 추가 발견)
| # | 문제 | 근거 |
|---|---|---|
| RC2 | `.shell` 클래스가 **전역에서 2번 다르게 정의** — main.css `padding-bottom: 80px` vs detail.css `calc(96px + var(--bottom-tab-bar-height))`. `class="shell"` 쓰는 16개 뷰가 **CSS 로드 순서에 따라** 다른 하단 패딩을 받음 | [main.css:12](frontend/app/src/assets/main.css#L12), [detail.css:12](frontend/app/src/assets/detail.css#L12) |
| RC3 | 하단 탭바 reserve 값 불일치 — 실제 탭바 높이는 `--bottom-tab-bar-height: calc(63px + safe-area)` 인데 main.css 셸은 `80px` **하드코딩**. 일부 셸만 토큰 사용 | [BottomTabBar.vue:107](frontend/app/src/components/layout/BottomTabBar.vue#L107), [main.css:18](frontend/app/src/assets/main.css#L18) |
| RC4 | `body` 배경(`--color-canvas-soft`)을 **Main/Login/Signup 3개 뷰만** `body` 클래스 토글로 적용. 나머지 뷰는 기본 흰 배경 → 넓은 화면에서 셸 양옆 거터 색이 페이지마다 다름 | [colors_and_type.css:79](frontend/app/src/assets/colors_and_type.css#L79), `document.body.class*` grep = MainView/SignupView/LoginView 만 |
| RC5 | `.app-header` 가 **main.css 와 Header.vue scoped 양쪽에 중복 정의**(주석에 "복제" 명시) → 드리프트 위험 | [main.css:23](frontend/app/src/assets/main.css#L23), [Header.vue:108](frontend/app/src/components/layout/Header.vue#L108) |

> 헤더 높이/타이틀 척도(`.topbar` vs `.app-header`)는 **별도 스프린트(FE-Header-Chrome)에서 이미 처리** — 이번 범위 아님.

---

## 0b. 범위

### ✅ 구현
- **T01 (RC1 — 보고된 점프 수정)**: 전역으로 스크롤바 거터를 항상 예약 → 페이지 전환 시 가용폭 불변 → 셸/탭바 좌우 점프 제거.
- **T02 (RC2 — `.shell` 전역 충돌 해소)**: `.shell` 단일 정의로 통합 + 추가 패딩이 필요한 화면(상세/글쓰기)은 **모디파이어**로 분리. 전역 같은 이름의 상충 규칙 제거.
- **T03 (RC3 — 하단 reserve 토큰화)**: 하드코딩 `80px` 제거, `--bottom-tab-bar-height` 토큰 기반으로 일원화.
- **T04 (RC4 — body 배경 통일)**: 모든 라우트에서 셸 뒤 거터 배경을 `--color-canvas-soft` 로 통일.

### ⚠️ 선택(후속 후보 — 이번에 안 해도 됨)
- **T05 (RC5 — 헤더 중복 제거)**: `.app-header` main.css 사본 제거(또는 Header.vue 단일화). 드리프트 정리용, 시각 변화 없음.

### ❌ 하지 말 것
- 480px 폰 폭 셸 구조 자체를 바꾸지 말 것(반응형 데스크톱 레이아웃 도입은 별도 스프린트).
- `.topbar`/`.app-header` 높이·타이포 손대지 말 것(FE-Header-Chrome 에서 처리됨).
- 채팅방 `.chatroom-topbar` 손대지 말 것.
- 16개 뷰의 `class="shell"` **마크업을 일괄 변경하지 말 것** — 가능한 CSS만. (모디파이어 추가가 불가피한 상세/글쓰기는 이미 `.shell--write` 선례 있음.)
- 백엔드/DB 변경 없음.

---

## 1. 태스크

### T01 — 스크롤바 거터 전역 고정 (RC1, 보고된 버그)

**파일**: `frontend/app/src/assets/colors_and_type.css` (전역 base 리셋이 있는 단일 소스)

[colors_and_type.css:78](frontend/app/src/assets/colors_and_type.css#L78) `html, body { margin:0; padding:0; }` 부근에 추가:

```css
/* AS-IS */
html, body { margin: 0; padding: 0; }

/* TO-BE */
html { scrollbar-gutter: stable; }   /* 스크롤바 유무와 무관하게 거터 항상 예약 → 페이지 전환 시 좌우 점프 제거 */
html, body { margin: 0; padding: 0; }
```

- `scrollbar-gutter: stable` 은 Chrome 94+/Firefox 97+/Safari 18.2+ 지원. 데모 환경(Chrome) 충분.
- **주의**: 셸이 짧아 원래 스크롤바가 없던 페이지(홈·마이)는 이제 항상 거터 폭만큼 콘텐츠 영역이 좁아진다 — 의도된 동작(모든 페이지가 동일 가용폭). 시각적으로 약간 좌측 정렬처럼 보이면 정상.
- 대안(저사양 브라우저까지): `html { overflow-y: scroll; }` 로 항상 스크롤바 표시. 단 빈 스크롤 트랙이 항상 보임. **권장은 `scrollbar-gutter: stable`** (트랙 미표시).

**완료 기준**:
- [ ] 홈 → 채팅 목록 → 글쓰기 → 마이페이지 순환 전환 시 셸·하단 탭바가 **좌우로 튀지 않음**.
- [ ] 스크롤이 긴 페이지와 짧은 페이지의 셸 좌측 가장자리 x좌표가 동일.

---

### T02 — `.shell` 전역 중복 정의 해소 (RC2)

**문제**: `.shell` 이 main.css(80px)와 detail.css(`calc(96px + var)`)에서 전역 중복 정의됨. `class="shell"` 쓰는 16개 뷰가 로드 순서에 의존.

**영향 뷰 (`class="shell"` 16개)**: Applicants, ApplyDonation, AuctionDetail, BidHistory, BuyNow, DonationComplete, MainView, MyBids, MyDonations, MyFavorites, MyPayments, MyPosts, MyTrades, PostDetail, TradeComplete, TradeType.

**방침 — 단일 `.shell` + 모디파이어**:
1. **`.shell` 기준 정의는 한 곳(main.css)만 유지** — 480 폭 / `margin:0 auto` / `min-height:100vh` / 하단 reserve는 **탭바만** 고려:
   ```css
   /* main.css .shell — 기준(canonical). 상세/글쓰기처럼 sticky 액션바가 없는 화면용 */
   .shell {
     max-width: 480px;
     margin: 0 auto;
     background: var(--color-canvas);
     min-height: 100vh;
     position: relative;
     padding-bottom: calc(16px + var(--bottom-tab-bar-height, 0px)); /* T03: 하드코딩 80px 제거 */
     box-shadow: 0 0 0 1px rgba(26, 18, 11, 0.04);
   }
   ```
2. **detail.css 의 `.shell` 규칙 제거** 하고, sticky 액션바가 있는 화면은 **모디파이어 `.shell--action`** 으로 추가 패딩만 얹는다:
   ```css
   /* detail.css — .shell 기본 정의 삭제, 모디파이어만 남김 */
   .shell--action { padding-bottom: calc(96px + var(--bottom-tab-bar-height, 0px)); } /* sticky 액션바 + 탭바 */
   .shell--notice { padding-bottom: calc(24px + var(--bottom-tab-bar-height, 0px)); }
   ```
3. sticky 하단 액션바가 있는 뷰(AuctionDetail/PostDetail/BuyNow/TradeComplete/DonationComplete 등)의 `<main class="shell">` → `<main class="shell shell--action">` 로 클래스 **추가**(기존 `.shell` 단독 정의에 의존하던 패딩을 모디파이어로 명시). **마크업 변경은 이 모디파이어 부여가 전부.**

> **[설계 결정 — 기본안 채택]**: 위 "단일 `.shell` + `--action` 모디파이어"를 기본으로 한다. 대안(뷰마다 `class="shell"`을 `shell--detail`/`shell--list` 등으로 전면 개명)은 마크업 변경 범위가 커서 제외. Codex는 **기본안**으로 구현하되, sticky 액션바 유무 판정이 모호한 뷰가 있으면 `[확인 필요]`로 표기하고 멈춘다.

**완료 기준**:
- [ ] `.shell` 전역 정의가 main.css **한 곳**에만 존재(detail.css 중복 제거).
- [ ] 16개 뷰의 하단 여백이 CSS 로드 순서와 무관하게 일정.
- [ ] sticky 액션바가 있는 상세/구매/완료 화면에서 **버튼이 콘텐츠/탭바에 가려지지 않음**.
- [ ] sticky 액션바가 **없는** 목록형 화면(MyPosts/MyBids 등)에서 하단에 과도한 빈 여백이 없음.

---

### T03 — 하단 탭바 reserve 토큰 일원화 (RC3)

T02 에 포함되어 처리됨(`padding-bottom` 들이 모두 `var(--bottom-tab-bar-height, 0px)` 기반). 추가 확인:

- 다른 CSS 파일에 남은 `padding-bottom: 80px` 류 **하드코딩 잔재**가 있으면 토큰 기반으로 교체.
- sticky 하단 바(액션바/제출바)들이 `bottom: var(--bottom-tab-bar-height, 0px)` 로 탭바 위에 정확히 얹히는지 확인(이미 write.css/detail.css 에 선례 있음 — [write.css:441](frontend/app/src/assets/write.css#L441), [detail.css:476](frontend/app/src/assets/detail.css#L476)).

**완료 기준**:
- [ ] `80px` 하단 하드코딩 잔재 0건.
- [ ] sticky 바가 하단 탭바와 겹치거나 사이가 뜨지 않음.

---

### T04 — body 배경 전역 통일 (RC4)

**문제**: 셸 양옆 거터 배경이 Main/Login/Signup 만 `--color-canvas-soft`, 나머지는 흰색.

**방침 — 전역 1곳에서 처리(뷰별 body 클래스 토글 제거 방향)**:

`colors_and_type.css` 의 `body` 규칙 배경을 거터 기준색으로 통일:
```css
/* colors_and_type.css body */
body {
  ...
  background: var(--color-canvas-soft);  /* AS-IS: var(--color-canvas) — 셸 양옆 거터 기준색으로 통일 */
}
```
- 셸 자체는 `.shell { background: var(--color-canvas) }` 로 흰색 유지 → 거터만 soft.
- 인증 화면(Login/Signup, `guestOnly`, 셸 없는 풀스크린)은 자체 배경을 갖고 있으므로 영향 점검: 이미 `min-height:100vh` 풀 배경이면 그대로, 아니면 회귀 확인.
- 기존 `body.main-body` 등 뷰별 토글은 **남겨도 무해**(같은 색)하나, 정리하려면 전역 통일 후 제거 가능(선택).

> **[확인 필요]**: 인증/풀스크린 뷰가 `--color-canvas-soft` 전역 배경과 충돌(이중 배경)하지 않는지 Codex 가 실제 렌더로 확인. 충돌 시 해당 뷰 컨테이너에 명시 배경 부여.

**완료 기준**:
- [ ] 모든 라우트에서 480 셸 **양옆 거터 색이 동일**(`--color-canvas-soft`).
- [ ] 로그인/회원가입 등 풀스크린 화면 배경 회귀 없음.

---

### T05 — (선택) `.app-header` 중복 제거 (RC5)

**파일**: `frontend/app/src/assets/main.css` 또는 `Header.vue`

- `.app-header` 가 main.css(line 23~)와 Header.vue scoped(line 108~) 양쪽에 동일 복제됨. Header.vue 가 컴포넌트로 자기 스타일을 갖고 있으므로 **main.css 쪽 `.app-header*` 블록 제거**가 안전(컴포넌트가 유일 소스).
- 단, main.css `.app-header` 를 참조하는 **비-컴포넌트 인라인 헤더가 없는지** grep 확인 후 제거. 있으면 T05 보류.

**완료 기준**:
- [ ] `.app-header` 정의가 한 곳(Header.vue)에만 존재.
- [ ] 홈/목록 헤더 시각 변화 없음.

---

## 2. 검증 시나리오 (Codex 자가 확인)

1. `npm run dev` → 홈 → 채팅 목록 → 글쓰기(타입) → 마이페이지 → 홈 순환: **셸·하단 탭바 좌우 점프 0px** (T01).
2. 게시글 상세/경매 상세/구매/거래완료: sticky 하단 버튼이 탭바 위에 정확히 얹히고 콘텐츠에 안 가림 (T02·T03).
3. 마이게시글/내입찰 등 목록형: 하단 빈 여백 과다 없음 (T02).
4. 넓은 데스크톱 창에서 각 페이지의 셸 양옆 거터 색 동일 (T04).
5. 로그인/회원가입 배경 회귀 없음 (T04).
6. (T05 시) 홈 헤더 외형 변화 없음.

---

## 3. 우선순위 / 작업량

| 태스크 | 내용 | 우선순위 | 작업량 |
|---|---|---|---|
| T01 | 스크롤바 거터 고정 (**보고된 버그**) | **P0** | XS (1줄 + 시각 확인) |
| T02 | `.shell` 전역 중복 해소 + 모디파이어 | P1 | S (CSS 2파일 + 상세/구매 뷰 클래스 추가) |
| T03 | 하단 reserve 토큰화 | P1 | XS (T02 에 포함) |
| T04 | body 배경 통일 | P2 | XS (1줄 + 회귀 확인) |
| T05 | `.app-header` 중복 제거 | P3(선택) | XS |

> **최소 조치**: T01 단독으로 사용자가 보고한 "전체 좌우 점프"는 사라진다. T02~T04 는 같은 통일감 결의 구조적 원인 제거(권장 동반).

---

## 4. 후속 후보 (이번 범위 아님)
- 인라인 `.topbar` 헤더들을 공용 `<PageHeader title back />` 컴포넌트로 추출(드리프트 방지) — FE-Header-Chrome 후속과 합류 가능.
- 480 셸을 데스크톱 반응형(2-컬럼/와이드)으로 확장.
- `body` 뷰별 클래스 토글 전면 제거(전역 배경으로 일원화 후).
