# sprint-fe-mytrades-redesign-spec — 내 거래(MyTrades) 화면 재정렬

> 대상: `frontend/app/src/views/MyTradesView.vue` (단일 파일 수정. 로직/데이터 흐름은 유지, **레이아웃·스타일만** 교정)
> 목표: 첨부 **1번 이미지(구매 탭)** 처럼 만든다. 현재 코드는 **2번 이미지(판매 탭)** = 비대하고 정렬이 어긋난 상태다.
> 디자인 단일 소스: `frontend/claude-design/claude_design_ver2/assets/mypage.css` 의 `.list-row*`, `.pill-*` 원본 규격. **이 규격을 임의로 키우지 말 것.**

---

## 0. 한 줄 요약 (왜 2번처럼 나오나)

현재 `MyTradesView.vue`의 `<style scoped>`가 디자인 시스템 원본(`.list-row` 64px·title 14.5px·pill 20px/11px)을 **전부 더 크게 덮어쓰고**, 상태칩을 잘못된 위치(우측 가격 아래)에 두었다. 그래서 탭이 거대하고, 폰트가 크고, 배지/가격 정렬이 어긋난다. **덮어쓰기를 걷어내고 원본 규격으로 되돌리는 것**이 작업의 본질이다.

---

## 1. 목표 vs 현재 (4가지 핵심 차이)

사용자 불만 → 원인 → 해결 매핑.

| # | 사용자 불만 | 현재(2번) | 목표(1번) |
|---|---|---|---|
| C1 | "판매·구매 탭이 너무 크다" | 역할탭 height 72→84px, font-size **21px** | 컴팩트 폴더탭. height ~**52px**, font ~**15px**, 카운트는 0.85em 보조 |
| C2 | "중간 연결이 이상하다" | 활성탭에도 `border-bottom`이 남아 패널과 **이음새 선**이 보임 | 활성탭은 아래 패널로 **이음새 없이 연결**(활성탭 bottom border 제거 + 위로 살짝 돌출), 비활성탭만 하단 divider 유지 |
| C3 | "폰트 크기가 전부 이상하다" | title 18~20px, price 18~20px, pill **28px/13px**, row min-height 128px | title **14.5px**, price **14px**, pill **20px/11px**, row 자연 높이(패딩 14px 20px) |
| C4 | "정렬이 이상하다" | 상태칩이 **우측 가격 아래**에 있고, 지역·온도·정식 날짜가 없음 | 상태칩을 **상단 배지줄 3번째**로 이동. 우측엔 **가격 + 온도(+0.5°C)** 만. 메타줄에 **지역** 추가, 날짜는 **YYYY.MM.DD** |

---

## 2. 목표 행(row) 구조 (1번 이미지 기준)

```
┌──────┬─────────────────────────────────────┬──────────────┐
│      │ [경매][구매][거래완료]   ← 배지줄 3개   │   285,000원  │ ← 가격(굵게)
│ 썸네일│ 다이슨 V11 무선청소기    ← 제목        │     +0.5°C   │ ← 온도(초록, 완료시만)
│ 64px │ 민지네집 · 강남구 · 2026.06.12 ← 메타  │              │
└──────┴─────────────────────────────────────┴──────────────┘
```

- 배지줄 순서: **거래유형(경매/나눔) → 역할(구매/판매) → 상태(거래완료/거래진행/취소됨)**
- 메타줄: **상대닉네임 · 지역 · 날짜(YYYY.MM.DD)** — 가운데 점은 `.list-row__sub-dot`
- 우측: **가격**(나눔이면 "무료 나눔" + `--mute`), 그 아래 **온도 델타**(`status==='COMPLETED'` & 값>0 일 때만, 색 `var(--color-positive-deep)`)
- 취소 건은 행 전체 `--dim`(opacity 0.6)

---

## 3. 작업 태스크

### T01 — 역할 폴더탭 축소 + 패널 연결 교정 (C1·C2)
`.trade-role-tabs__btn` 스타일 교체:
- `height: 52px` (현재 72/84 제거. `@media` 분기의 84px도 같이 정리)
- `font-size: 15px` (현재 21px)
- 카운트 `strong`은 `0.85em` 유지(이미 있음)
- **활성탭**: `box-shadow: inset 0 3px 0 var(--color-primary)` 유지하되 `border-bottom` 을 **제거**(=배경색이 아래 패널과 같은 `--color-canvas`라 이음새가 사라짐).
- **비활성탭**: `border-bottom: 1px solid rgba(20,17,13,.12)` 유지(divider). 배경은 `#eeeae4`(눌린 느낌).
- 두 탭 사이 구분선 `border-left` 유지.

### T02 — 상태 필터칩 정리 (경미)
`.trade-status-tabs__btn` 는 대체로 OK. 다만 비대해 보이지 않게:
- `height: 40px`, `font-size: 14px`, padding 축소. 활성칩은 `--color-primary` 채움 유지.

### T03 — 행(row) 규격을 디자인 원본으로 환원 (C3)
`MyTradesView.vue`의 `.trade-row` / `.list-row__*` / `.pill-*` 덮어쓰기를 **삭제**하고 아래 원본 값으로 맞춘다(원본: `claude_design_ver2/assets/mypage.css` 319~456):
- `.trade-row` grid `64px 1fr auto`, `gap:14px`, `padding:14px 20px`, `min-height` 제거, `align-items:center`
- `.list-row__thumb` 64×64, radius 12
- `.list-row__title` **14.5px / weight 600**, 1줄 말줄임(`white-space:nowrap; text-overflow:ellipsis`)
- `.list-row__sub` **12.5px / mute**
- `.list-row__price` **14px / weight 700**, `font-variant-numeric: tabular-nums`
- `.pill-trade / .pill-role / .pill-status` **height 20px / font 11px / padding 0 8px**
- `@media(min-width:430px)`에서 행/폰트를 키우던 블록 **삭제**(원본은 모바일 고정 규격)

> 가능하면 위 클래스 중복 정의를 scoped에서 들어내고, 전역 `mypage.css`에 이미 있는 정의를 재사용. (전역에 없으면 동일 값으로 scoped 1벌만 둔다.)

### T04 — 상태칩을 배지줄로 이동 (C4)
`<template>` 수정:
- `list-row__head` 안에 `pill-trade`, `pill-role` **다음 3번째로** `pill-status` 추가.
- `list-row__right` 에서 기존 `pill-status` **제거**. 우측엔 가격 + (아래 T05) 온도만 남긴다.

### T05 — 우측 온도 델타 추가 (C4)
- `list-row__right` 의 가격 아래에 온도 표시:
  - 조건: `trade.status === 'COMPLETED'` && `tempDelta > 0`
  - 스타일: `font-size:11px; font-weight:700; color:var(--color-positive-deep)`, 텍스트 `+{tempDelta.toFixed(1)}°C`
- **데이터 의존** → §4 참조(없으면 이 블록은 렌더 안 됨, 안전).

### T06 — 메타줄: 지역 추가 + 날짜 포맷 (C4)
- 메타줄을 `닉네임 · 지역 · 날짜` 3분할로. 점은 `.list-row__sub-dot` 2개.
- `tradeDate()` 포맷을 **`YYYY.MM.DD`** 로 변경:
  - 현재: `toLocaleDateString('ko-KR',{month:'short',day:'numeric'})` → "6월 12일" ❌
  - 변경: `toLocaleDateString('ko-KR',{year:'numeric',month:'2-digit',day:'2-digit'}).replace(/\.\s?/g,'.').replace(/\.$/,'')` → "2026.06.12" ✅ (또는 동등한 직접 포맷)
- **지역**은 §4 데이터 의존.

---

## 4. 데이터 의존(지역·온도) 처리 방침 — ⚠️ 백엔드 미구현

`MyTrade` 타입(`frontend/app/src/types/mypageLists.ts`)에 **`counterpartRegion`, `tempDelta` 필드가 없다.** 온도 도메인은 Sprint 7(미착수)이고 거래 API 응답에도 지역이 없다.

**프론트 단독 작업 범위에서는 다음 원칙으로 처리한다(백엔드 변경 금지):**
1. **옵셔널 렌더**: `trade.counterpartRegion` / `trade.tempDelta` 가 있으면 표시, 없으면(undefined) 해당 span/블록을 `v-if`로 숨긴다. → 지금은 자동으로 안 보이고, 백엔드가 필드를 추가하면 코드 변경 없이 나타난다.
2. 타입에 옵셔널 필드만 추가(런타임 영향 없음):
   ```ts
   counterpartRegion?: string | null
   tempDelta?: number | null
   ```
3. **레이아웃은 이 두 필드가 없어도 1번 이미지 비율로 정렬되어야 한다**(지역·온도는 부가 정보). C1~C3, 배지줄 상태칩 이동, 폰트 환원은 **데이터와 무관하게 즉시 적용**된다.

> 지역·온도를 실제로 채우려면 별도 백엔드 태스크 필요(거래 목록 DTO에 상대 지역, 거래 완료시 온도 변화량 포함). 이번 스펙 범위 밖 — 필요하면 `sprint-plan`으로 분리.

---

## 5. 수용 기준 (DoD)

```
[ ] 역할탭(판매/구매) 높이 ~52px, 글자 ~15px로 줄었다 (2번처럼 거대하지 않다)
[ ] 활성탭과 아래 패널 사이에 이음새 선이 보이지 않는다(연결됨), 비활성탭만 하단 divider
[ ] 상태칩(거래완료/거래진행/취소됨)이 상단 배지줄 3번째에 있다 (우측 아님)
[ ] 우측엔 가격만, 완료건은 그 아래 +x.x°C(초록) — 데이터 있을 때만
[ ] 제목 14.5px / 가격 14px / pill 20px·11px 로 환원 (min-height·430px 확대 블록 제거)
[ ] 메타줄 = 닉네임 · 지역 · 2026.06.12 형식 (지역은 데이터 있을 때만)
[ ] 취소 건은 dim 처리
[ ] npm run build / type-check 통과 (frontend/app)
[ ] 데이터 흐름(useMyPageLists, 필터/페이지네이션)은 건드리지 않았다
```

검증: `cd frontend/app && npm run type-check && npm run build`

---

## 6. 그대로 붙여 쓸 개발자 지시문 (copy-paste)

> `frontend/app/src/views/MyTradesView.vue` 한 파일만 수정해줘. 로직·데이터 흐름(useMyPageLists, 필터, 페이지네이션, openTrade)은 그대로 두고 **레이아웃과 스타일만** 교정한다. 목표는 `_workspace/sprint-fe-mytrades-redesign-spec.md` 의 1번 이미지 형태다.
>
> 1. 역할탭(`.trade-role-tabs__btn`): height 52px, font-size 15px로 축소. 활성탭은 `border-bottom` 제거해 아래 패널과 이음새 없이 연결되게 하고 `inset 0 3px 0 var(--color-primary)` 액센트 유지. 비활성탭만 하단 divider. `@media(min-width:430px)`의 탭 84px 확대 제거.
> 2. 행/배지/가격 스타일 덮어쓰기를 걷어내고 디자인 원본(`claude_design_ver2/assets/mypage.css` `.list-row*`, `.pill-*`) 규격으로 환원: 제목 14.5px·가격 14px·pill 20px/11px, 행 padding 14px 20px, min-height 및 430px 확대 블록 삭제.
> 3. 상태칩(`pill-status`)을 `list-row__right`에서 빼서 `list-row__head` 배지줄 3번째(경매/나눔 → 구매/판매 → 상태)로 옮긴다.
> 4. 우측엔 가격만 두고, `status==='COMPLETED' && tempDelta>0` 일 때만 가격 아래에 `+x.x°C`(11px/700, `var(--color-positive-deep)`)를 표시한다.
> 5. 메타줄을 `닉네임 · 지역 · 날짜`로. 날짜는 `2026.06.12`(YYYY.MM.DD). `counterpartRegion`·`tempDelta`는 `MyTrade`에 옵셔널 필드로 추가하고 값이 없으면 `v-if`로 숨긴다(백엔드는 건드리지 말 것).
> 6. 끝나면 `cd frontend/app && npm run type-check && npm run build` 돌려서 통과 확인하고, 바꾼 부분과 남은 리스크 보고해줘.

---

## 부록 — 디자인 원본 규격 (복붙용)

```css
/* claude_design_ver2/assets/mypage.css 발췌 — 이 값을 키우지 말 것 */
.list-row        { grid-template-columns: 64px 1fr auto; gap:14px; padding:14px 20px; align-items:center; }
.list-row__thumb { width:64px; height:64px; border-radius:12px; }
.list-row__head  { display:flex; gap:6px; flex-wrap:wrap; margin-bottom:4px; }
.list-row__title { font-size:14.5px; font-weight:600; white-space:nowrap; text-overflow:ellipsis; overflow:hidden; }
.list-row__sub   { font-size:12.5px; color:var(--color-mute); gap:6px; }
.list-row__sub-dot { width:3px; height:3px; border-radius:50%; background:currentColor; opacity:.5; }
.list-row__right { display:flex; flex-direction:column; align-items:flex-end; gap:4px; }
.list-row__price { font-size:14px; font-weight:700; font-variant-numeric:tabular-nums; }
.list-row__price--mute { color:var(--color-mute); font-weight:500; }
.pill-trade,.pill-role,.pill-status { height:20px; padding:0 8px; border-radius:9999px; font-size:11px; }
.pill-trade--auction  { background:var(--color-ink);     color:var(--color-canvas); }
.pill-trade--donation { background:var(--color-primary); color:var(--color-on-primary); }
.pill-role            { background:var(--color-canvas-soft); color:var(--color-body); font-weight:600; }
.pill-status--completed{ background:var(--color-canvas-soft); color:var(--color-mute); }
.pill-status--in-trade { background:#fbe9bd; color:var(--color-warning-content); }
.pill-status--canceled { background:var(--color-canvas-soft); color:var(--color-mute); }
```
