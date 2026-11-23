# Sprint FE-Header-Chrome 스펙 — `.topbar` 헤더를 `.app-header`와 공유 크롬 정렬

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 프론트엔드 전용(`frontend/app/src`). 백엔드 변경 없음.
> 한 줄 요약: 하위 화면 헤더(`.topbar`)와 루트 화면 헤더(`.app-header`, 홈/마이페이지)가 높이·여백·타이틀 척도가 어긋나 위화감이 있다. **공유 크롬(높이·좌우 여백·타이틀 타이포)만** `.app-header` 기준으로 정렬한다. 뒤로가기 버튼·가운데 정렬(하위 화면 위계)은 **유지**한다. 채팅방(`.chatroom-topbar`)은 이번 범위 **제외**.

---

## 0. 배경 — 현재 상태 (검증 완료)

헤더가 2종류로 존재하며, 토큰이 어긋나 페이지 전환 시 헤더 높이/타이틀이 튄다.

| 토큰 | `.app-header` (기준) | `.topbar` (맞출 대상) |
|---|---|---|
| 위치 | [Header.vue:109](frontend/app/src/components/layout/Header.vue#L109) | [detail.css:24](frontend/app/src/assets/detail.css#L24) |
| 세로 패딩 | `14px` | `12px` ← 어긋남 |
| 좌우 패딩 | `20px` | `8px` ← 어긋남 |
| 타이틀 | `font-display` / 900 / 22px / 왼쪽 (브랜드) | `font-body` / 700 / 16px / 가운데 |
| border-bottom | `1px solid rgba(26,18,11,0.06)` | 동일 ✅ |
| background | `var(--color-canvas)` | 동일 ✅ |
| sticky/z-index | `sticky` / 30 | 동일 ✅ |

- `.topbar`는 **27개 뷰가 공유**(각 뷰에 인라인 `<header class="topbar">`, CSS는 `detail.css` 한 곳). → **CSS 한 파일만 고치면 27개 화면 동시 반영.**
- `.topbar--overlay` 변형 존재([detail.css:36](frontend/app/src/assets/detail.css#L36)) — 상세 페이지에서 갤러리 이미지 위에 `position:absolute`로 겹침. `.topbar`의 패딩을 상속하므로 **회귀 확인 대상**.
- 채팅방 `ChatRoomView`는 `.chatroom-topbar`라는 **별도 클래스**(아바타+상대 닉네임 구조) → 이번 스펙 **무관/제외**.

---

## 0b. 범위

### ✅ 구현
1. `.topbar` 세로 패딩 `12px → 14px` (=`.app-header` 높이 일치).
2. `.topbar` 좌우 패딩 `8px → 12px` (back 버튼 보정값 — 아래 T01 근거 참조).
3. `.topbar__title` 타이포를 `16px/700 → 17px/800`로 (루트 22px과 같은 가족감, 하위라 한 단계 작게). font-body·가운데 정렬·ellipsis 유지.

### ❌ 하지 말 것
- 뒤로가기 버튼 제거·왼쪽 정렬 전환 금지 (하위 화면 위계 유지 — 루트처럼 만들지 않는다).
- `.topbar__title`을 `font-display`/브랜드체로 바꾸지 말 것 (루트와 동일화 X).
- 채팅방 `.chatroom-topbar` 손대지 말 것 (별도 스펙).
- 각 뷰의 인라인 `<header class="topbar">` 마크업 변경 금지 — **CSS만** 수정. (컴포넌트화는 별도 스프린트 후보)
- `.app-header`(Header.vue) 수정 금지 — 이쪽이 기준이므로 그대로 둔다.
- 백엔드/DB 변경 없음.

---

## 1. 태스크 — T01: `.topbar` 공유 크롬 정렬

**파일**: `frontend/app/src/assets/detail.css`

**변경 1 — `.topbar` 패딩** ([detail.css:24](frontend/app/src/assets/detail.css#L24)):
```css
/* AS-IS */
.topbar {
  ...
  padding: 12px 8px 12px 8px;
  ...
}
/* TO-BE */
.topbar {
  ...
  padding: 14px 12px;   /* 세로 14px = .app-header 높이 일치 / 좌우 12px = back 버튼 보정 */
  ...
}
```
> **좌우 12px 근거(back 버튼 보정)**: `.app-header`는 브랜드 텍스트가 좌측 20px에서 시작한다. `.topbar`의 좌측은 40px 폭 `.iconbtn`(글리프 가운데 정렬) 칸이라, 패딩을 20px까지 주면 뒤로가기 화살표가 과하게 안쪽으로 밀린다. 12px이면 탭 타깃은 가장자리에 가깝게 두면서 화살표 광학 위치가 20px 콘텐츠 라인 근처에 떨어진다. (grid `44px 1fr auto` 구조는 유지)

**변경 2 — `.topbar__title` 타이포** ([detail.css:46](frontend/app/src/assets/detail.css#L46)):
```css
/* AS-IS */
.topbar__title {
  font-family: var(--font-body);
  font-weight: 700;
  font-size: 16px;
  ...
}
/* TO-BE */
.topbar__title {
  font-family: var(--font-body);   /* 유지 — 브랜드체로 바꾸지 않음 */
  font-weight: 800;
  font-size: 17px;
  ...                              /* letter-spacing/center/ellipsis/padding 등 나머지 유지 */
}
```

**완료 기준**:
- [ ] `.topbar` 세로 패딩 14px로 변경, 홈/마이페이지 ↔ 글쓰기/채팅목록/상세 전환 시 헤더 높이가 튀지 않는다.
- [ ] `.topbar__title` 17px/800 적용, font-body·가운데 정렬·ellipsis 유지.
- [ ] grid 컬럼(`44px 1fr auto`)·뒤로가기 버튼·우측 spacer 구조 그대로.
- [ ] `.topbar--overlay`(상세 이미지 위 헤더) 깨짐 없음 — 화살표가 잘리거나 이미지 밖으로 나가지 않음.
- [ ] `.chatroom-topbar`(채팅방)는 변경 없음.

---

## 2. 검증 시나리오 (Codex 자가 확인)

1. `npm run dev` → 홈(나눔터) → 하단 탭 마이페이지: 헤더 높이 동일(기존부터 OK).
2. 홈 → 글쓰기(타입 선택) → 나눔 글쓰기 / 경매 글쓰기: 헤더 높이가 홈과 같은 리듬, 타이틀이 같은 가족감.
3. 게시글 상세(이미지 갤러리 위 `.topbar--overlay`): 뒤로가기 화살표 정상 표시·탭 가능.
4. 채팅 목록: 타이틀 "채팅" 17px/800 가운데 정렬.
5. 채팅방 진입: 헤더(`.chatroom-topbar`) **변화 없음** 확인.

---

## 3. 영향 화면 (CSS 한 곳 변경으로 동시 반영 — 참고용, 개별 수정 아님)

`.topbar` 사용 27개 뷰: AiSuggest, Applicants, ApplyDonation, AuctionDetail, BidHistory, BuyNow, Charge, ChatRoomList, DonationComplete, EditPost, MyBids, MyDonations, MyFavorites, MyPayments, MyPosts, MyTrades, Notifications, PointLedger, PostDetail, PostWriteType, ReceivedThanks, TemperatureHistory, ThanksMessage, TradeComplete, TradeType, WriteAuction, WriteDonation.

---

## 4. 작업량 추정
- 단일 CSS 파일 2개 룰 수정. 빌드/타입 영향 없음. **XS (~10분 + 시각 회귀 확인).**

## 5. 후속 후보 (이번 범위 아님)
- 인라인 `.topbar`들을 공용 `<PageHeader title back />` 컴포넌트로 추출 (드리프트 방지).
- 채팅방 `.chatroom-topbar`를 같은 크롬 척도로 정렬.
