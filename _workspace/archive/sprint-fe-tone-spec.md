# Sprint FE-Tone 구현 스펙 — ver1 → ver2 톤 리스킨 + 미구현 화면 계획

> 작성일: 2026-05-27
> 대상 영역: 프론트엔드 (`frontend/app`)
> 작성 트리거: `frontend/claude-design/claude_design_ver2/` 신규 추가
> 검증자: 사용자가 직접 dev 서버 띄워서 `localhost:5173` 시각 확인

---

## 0. 진단 요약

| 항목 | 결과 |
|---|---|
| ver1 vs ver2 `colors_and_type.css` | **100% 동일** (토큰 변경 없음) |
| ver1 vs ver2 공통 CSS (auth/main/detail/chat/mypage/flows/write) | **100% 동일** |
| ver2 신규 CSS | `admin.css`, `notify.css` 2개 추가 |
| ver2 신규 HTML 프로토타입 | 40+개 (관리자 11개 포함) |
| 기존 화면 HTML (Login/Signup/Main) | ver1 = ver2 동일 |
| `frontend/app/src/assets/colors_and_type.css` | ver1/ver2 토큰과 동일 |
| `frontend/app/src/*.vue` 인라인 색 하드코딩 | **없음** (클래스만 사용) |
| **누리끼리함 진짜 원인** | `frontend/app/src/style.css` 의 `#f5f0e6` 하드코딩 (이전 크림) |

**결론:** 토큰/CSS는 이미 ver2와 정합. 오직 `style.css`의 페이지 셸 배경이 토큰을 안 거치고 옛날 크림을 박아둔 것이 누리끼리함의 원인.

---

## Part A — ver2 톤 리스킨 (즉시 실행)

### A1. `frontend/app/src/style.css` 토큰화

**파일:** `frontend/app/src/style.css`

**변경 사항:**

```css
/* 변경 전 (현재) */
html { background: #f5f0e6; }
body { background: #f5f0e6; color: #14110d; }

/* 변경 후 (ver2 가이드 — 페이지 셸 = 중성 라이트 그레이) */
html { background: var(--color-canvas-soft); }   /* #f3f3f5 */
body { background: var(--color-canvas-soft); color: var(--color-ink); }
```

**근거:** `claude_design_ver2/PROJECT_CONTEXT.md §3` —
> 카드/페이지 배경은 *순백 + 채도 낮춘 크림* 조합으로 선명하게.
> 캐러멜은 브랜드/포커스/CTA 강조에만 사용 — 페이지 전체를 누런 톤으로 깔지 않습니다.

**완료 기준:**
- [ ] `style.css` 내 모든 색상 값이 `var(--color-*)` 토큰을 거침
- [ ] dev 서버 실행 후 Login/Signup/Main 페이지 배경이 누런 톤이 아닌 라이트 그레이로 보임

---

### A2. ver2 신규 CSS 자산 이식

**원본:**
- `frontend/claude-design/claude_design_ver2/assets/admin.css`
- `frontend/claude-design/claude_design_ver2/assets/notify.css`

**대상:**
- `frontend/app/src/assets/admin.css`
- `frontend/app/src/assets/notify.css`

**작업:**
1. 두 파일을 그대로 복사
2. `frontend/app/src/main.ts`에 import 추가:
   ```ts
   import './assets/admin.css'
   import './assets/notify.css'
   ```

**근거:** 미구현 화면(관리자/알림) 작업 시 사전 준비. 기존 화면에 영향 없음 (스코프된 클래스).

**완료 기준:**
- [ ] 두 CSS 파일 복사 완료
- [ ] `main.ts` import 순서 유지 (colors_and_type → 도메인 CSS → style.css)
- [ ] dev 서버에서 기존 화면(Login/Signup/Main) 시각 회귀 없음

---

### A3. 회귀 검증 — 기존 화면 ver2 정합 점검

**범위:** Login / Signup / Main 3개 화면

**점검 항목 (사용자가 시각 확인):**
- [ ] 페이지 외곽 배경 = `#f3f3f5` (중성 그레이) — 누런 톤 아님
- [ ] 카드 내부 = `#ffffff` (순백) — 명확한 elevation 대비
- [ ] 카드에 drop shadow 없음 (PROJECT_CONTEXT.md §3 "그림자 없음")
- [ ] 보더 색이 누런 베이지가 아닌 회베이지 (auth: `#e0dacc`, main: `#e7e1d2`) — 이미 CSS에 반영
- [ ] CTA(로그인 버튼 등)만 캐러멜 강조, 나머지는 중성

**스코프 외 (이번 스프린트 건드리지 않음):**
- 라우팅 / 인증 가드
- API 연동 / 에러 코드 매핑
- Pinia 스토어 / composable 로직
- 새 화면 추가

---

## Part B — 미구현 화면 구현 계획 (Phase 분해)

### B0. 현황

| 분류 | 구현 완료 | 디자인 있음 | 미구현 |
|---|---|---|---|
| 인증 | Login, Signup | Login, Signup | — |
| 메인 | Main | Main | — |
| 게시글 | — | PostDetail, EditPost, WriteAuction, WriteDonation | **4개** |
| 나눔 | — | ApplyDonation, Applicants, DonationComplete | **3개** |
| 경매 | — | AuctionDetail, BidHistory, BidModal, BuyNow | **4개** |
| 거래 | — | TradeType, TradeComplete | **2개** |
| 결제 | — | Payment | **1개** |
| 채팅 | — | ChatRoomList, ChatRoom | **2개** |
| 마이페이지 | — | MyPage, MyPosts, MyBids, MyFavorites, MyTrades, MyPayments, EditProfile, Withdraw | **8개** |
| 온도/감사 | — | TemperatureHistory, ThanksMessage, ReceivedThanks | **3개** |
| 알림 | — | Notifications, NotificationDropdown | **2개** |
| 공지 | — | NoticeList, NoticeDetail | **2개** |
| 신고 | — | Report | **1개** |
| 관리자 | — | AdminLogin, AdminDashboard, AdminMembers, AdminMemberDetail, AdminPosts, AdminAuctions, AdminPayments, AdminNotices, AdminNoticeEdit, AdminReports, AdminReportDetail | **11개** |
| **합계** | **3** | **46** | **43** |

### B1. Phase 분해 (백엔드 스프린트와 정합)

| Phase | 화면 | 백엔드 의존 | 우선순위 |
|---|---|---|---|
| **FE-2 게시글** | PostDetail, EditPost, WriteAuction, WriteDonation | 백엔드 Sprint 2 (게시글) | ★★★ |
| **FE-3 나눔** | ApplyDonation, Applicants, DonationComplete | 백엔드 Sprint 3 (나눔) | ★★★ |
| **FE-4 경매** | AuctionDetail, BidHistory, BidModal, BuyNow | 백엔드 Sprint 4 (경매) | ★★★ |
| **FE-5 거래·채팅** | TradeType, TradeComplete, ChatRoomList, ChatRoom | 백엔드 Sprint 5 | ★★★ |
| **FE-6 결제** | Payment | 백엔드 Sprint 6 | ★★ |
| **FE-7 마이페이지** | MyPage, MyPosts, MyBids, MyFavorites, MyTrades, MyPayments, EditProfile, Withdraw | 회원 API + 도메인 통계 API | ★★ |
| **FE-8 온도/감사** | TemperatureHistory, ThanksMessage, ReceivedThanks | 백엔드 Sprint 7 | ★ |
| **FE-9 알림** | Notifications, NotificationDropdown | 백엔드 Sprint 8 (WebSocket) | ★ |
| **FE-10 공지·신고** | NoticeList, NoticeDetail, Report | 백엔드 Sprint 9-10 | ★ |
| **FE-11 관리자** | Admin* 11개 | 백엔드 Sprint 11 | ★ |

### B2. 재사용 컴포넌트 (Phase 진입 전 추출 권장)

| 컴포넌트 | 파일 위치 (예상) | 필요 시점 | 출처 |
|---|---|---|---|
| `StatusBadge` (post/auction/trade 상태) | `components/badge/StatusBadge.vue` | FE-2 | main.css `.b-status--*` |
| `TradeBadge` (나눔/경매) | `components/badge/TradeBadge.vue` | FE-2 | main.css `.b-trade--*` |
| `PriceDisplay` (경매 가격 + 카운트다운) | `components/post/PriceDisplay.vue` | FE-2 | main.css `.price-big`, `.countdown` |
| `BaseModal` | `components/ui/BaseModal.vue` | FE-4 (BidModal) | flows.css `.flow-modal__*` |
| `BaseTabs` | `components/ui/BaseTabs.vue` | FE-7 (마이페이지 탭) | mypage.css `.tabs__*` |
| `ChatBubble`, `ChatComposer` | `components/chat/` | FE-5 | chat.css |
| `AdminTable`, `AdminPagination` | `components/admin/` | FE-11 | admin.css |
| `EmptyState`, `ErrorBox` | `components/ui/` | FE-2 | main.css `.empty`, `.errorbox` |

### B3. 예상 수정 파일 (Phase별 첫 화면 기준)

**FE-2 PostDetail 예시:**
```
신규:
  frontend/app/src/views/PostDetailView.vue
  frontend/app/src/components/post/PostGallery.vue
  frontend/app/src/components/badge/StatusBadge.vue
  frontend/app/src/components/badge/TradeBadge.vue
  frontend/app/src/composables/usePostDetail.ts
수정:
  frontend/app/src/router/index.ts  (라우트 추가: /posts/:id)
  frontend/app/src/stores/postStore.ts  (단건 조회 액션 추가)
  frontend/app/src/types/post.ts  (PostDetail 타입 추가)
참고 (디자인 청사진):
  frontend/claude-design/claude_design_ver2/PostDetail.html
  frontend/claude-design/claude_design_ver2/postdetail-app.jsx
  frontend/claude-design/claude_design_ver2/postdetail-components.jsx
  frontend/claude-design/claude_design_ver2/postdetail-data.jsx
```

### B4. 다음 스텝 결정 포인트 (사용자 결정 필요)

1. **백엔드-프론트 동행 vs 프론트 선행**
   - 동행: FE-2 + 백엔드 Sprint 2 동시 진행 (API 완성도 ↑)
   - 선행: FE 화면 먼저 mock 데이터로 만들고 추후 API 연결 (속도 ↑)

2. **풀스택 Sprint 묶음 정책**
   - 옵션 A: 백엔드 Sprint N과 같은 도메인의 FE-N을 한 묶음으로 진행
   - 옵션 B: 백엔드/프론트를 별도 트랙으로 분리

3. **관리자 화면 시점**
   - MVP 직전(Sprint 11)까지 유보 vs 일찍 끼워 넣기

---

## 함정 포인트 (CLAUDE.md §14 발췌 — 프론트 관련)

| 함정 | 내용 | 처리 |
|---|---|---|
| 프론트 auth 응답 불일치 | 디자인 참고본은 과거 `{token, user}` 전제 | 백엔드 기준 `{accessToken, refreshToken, user}` 사용 (이미 정합) |
| ver2 새 화면의 mock 데이터 | `*-data.jsx`에 하드코딩된 데이터 있음 | composable에서 fetch로 대체, 실패 시 mock 폴백 금지 |
| Wise DS 색 발명 금지 | 새 hex 박지 말고 `var(--color-*)` 토큰만 | 인라인 색 발견 시 토큰 치환 후 PR |

---

## DoD (Sprint FE-Tone 완료 기준)

```
[ ] Part A — A1, A2, A3 모두 완료
[ ] dev 서버 (localhost:5173) 에서 Login/Signup/Main 시각 회귀 없음
[ ] 페이지 배경이 라이트 그레이(#f3f3f5)로 보임 (누런 톤 X)
[ ] 카드 그림자 없음, 보더 회베이지 톤 유지
[ ] `frontend/app/src/style.css` 의 모든 색상이 토큰 경유
[ ] docs/구현_체크리스트.md, docs_taesun/구현_체크리스트_최태선.md 두 파일 모두 [x] 갱신
[ ] Part B 의 Phase 분해 사용자 검토 완료
```
