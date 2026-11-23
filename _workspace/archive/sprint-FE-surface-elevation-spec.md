# Sprint FE-Surface-Elevation 스펙 — 라이트 모드 카드↔배경 분리(cold gray elevation)

> 작성: 2026-06-25 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 프론트엔드 전용(`frontend/app/src`). 백엔드 변경 없음.
> 한 줄 요약: 라이트 모드에서 흰 카드(`--color-canvas #ffffff`)가 거의 흰 배경(`--color-canvas-soft #f3f3f5`) 위에 묻혀 경계가 안 보인다(명도차 ~3%, `.card`엔 border도 없음). **차가운 회색 톤을 유지한 채** 카드는 순백에서 아주 살짝만 내려 깨끗함을 유지하고, 배경은 두 톤 내려 분리를 만든다. 추가로 `.card`에 옅은 기본 그림자를 부여한다. **다크모드는 이번 범위 제외(라이트만).**

---

## 0. 배경 — 현재 상태 (검증 완료)

| 토큰 | 현재 값 | 문제 |
|---|---|---|
| `--color-canvas` (카드=기본 surface) | `#ffffff` | 순백 |
| `--color-canvas-soft` (body 배경) | `#f3f3f5` | 카드와 명도차 ~3% → 카드가 배경에 묻힘 |
| `.card` ([colors_and_type.css:270](frontend/app/src/assets/colors_and_type.css#L270)) | border 없음 + shadow 없음 | 경계선·그림자 둘 다 없어 분리 단서가 0 |

- body 배경은 `--color-canvas-soft`로 설정됨 ([colors_and_type.css:94](frontend/app/src/assets/colors_and_type.css#L94)).
- 앱에 `prefers-color-scheme`/다크 테마 구현 **없음**(grep 결과 0건). 사용자가 본 "야간모드 구분됨"은 브라우저 자동 다크가 흰 페이지를 반전시켜 인위적 대비를 준 것. 라이트 설계 자체가 분리 단서 부재 → 이번에 라이트만 고친다.
- 토큰은 `:root`에 있어 **이 파일 한 곳만 고치면 전 화면 일괄 반영**.

### 디자인 방향 (사용자 확정)
- **차가운 회색 유지** (아이보리/warm 아님).
- **카드(기본)**: 순백에서 아주 살짝만 ↓ — 깨끗하게 보여야 함.
- **배경**: 두 톤 ↓, 차가운 회색.

---

## 0b. 범위

### ✅ 구현
1. `--color-canvas` `#ffffff → #fbfbfc` (순백에서 살짝만 ↓, cool, 깨끗함 유지).
2. `--color-canvas-soft` `#f3f3f5 → #eaeaed` (두 톤 ↓, cold gray).
3. `.card`에 `box-shadow: var(--shadow-soft)` 기본 부여 (톤차 + 옅은 그림자로 확실히 분리).

### ❌ 하지 말 것
- 따뜻한 아이보리/크림 톤으로 되돌리지 말 것 (cold gray 유지 — R≈G≈B, B만 미세하게 높여 cool).
- `.card`에 border 추가 금지 (톤차 + 그림자 기반으로만 분리).
- 다른 surface 토큰(`--color-primary-pale #f6f6f7` 등)·`main.css`의 하드코딩 `#e5e5e7` border는 **이번 범위 제외** (이미 cold gray 계열, 후속 후보).
- 다크모드/테마 토글 도입 금지 (별도 스프린트).
- 타이포·간격·radius 등 다른 토큰 변경 금지.
- 백엔드/DB 변경 없음.

---

## 1. 태스크 — T01: surface 토큰 cold gray elevation 조정

**파일**: `frontend/app/src/assets/colors_and_type.css`

**변경 1 — surface 토큰** ([colors_and_type.css:30-31](frontend/app/src/assets/colors_and_type.css#L30)):
```css
/* AS-IS */
--color-canvas:            #ffffff;  /* 순백 카드 배경 — 선명도 우선 */
--color-canvas-soft:       #f3f3f5;  /* 중성 라이트 그레이 서페이스 (이전 크림 #f5f0e6) */

/* TO-BE */
--color-canvas:            #fbfbfc;  /* 거의 순백 — 순백에서 살짝만 ↓, 카드 기본 surface */
--color-canvas-soft:       #eaeaed;  /* cold gray 배경 — 카드보다 두 톤 ↓로 분리 */
```

**변경 2 — `.card` 기본 그림자** ([colors_and_type.css:270](frontend/app/src/assets/colors_and_type.css#L270)):
```css
/* AS-IS */
.card {
  background: var(--color-canvas);
  color: var(--color-ink);
  padding: var(--space-xl);
  border-radius: var(--radius-xl);
}
/* TO-BE */
.card {
  background: var(--color-canvas);
  color: var(--color-ink);
  padding: var(--space-xl);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-soft);   /* 톤차 + 옅은 그림자로 배경과 분리 */
}
```
> `.card-sage`(배경=`--color-canvas-soft`)는 이제 배경색과 같아진다. 카드 자체 그림자가 있으므로 분리는 유지되나, 시각 회귀에서 `.card-sage` 사용처가 너무 묻히면 보고만 하고 임의 수정하지 말 것(별도 판단).

**완료 기준**:
- [ ] `--color-canvas #fbfbfc`, `--color-canvas-soft #eaeaed` 적용.
- [ ] 카드가 배경 위에 또렷이 떠 보임 (명도차 + 그림자). 카드는 여전히 깨끗한 (거의)흰색.
- [ ] 톤이 cold gray 유지 — 누렇거나 크림빛으로 보이지 않음.
- [ ] `.card`에 border가 추가되지 않았다 (그림자만).
- [ ] 다른 토큰·다른 파일 변경 없음.

---

## 1b. 태스크 — T02: 카드 안 줄 구분선(divider) 강화 + 토큰 통일

> 배경: 카드끼리 구분(블록 사이 `8px/4px solid var(--color-canvas-soft)` 갭)은 T01에서 `--color-canvas-soft`가 `#eaeaed`로 진해지며 자동 개선된다. **남는 문제는 카드 *안*의 리스트 행 구분선** — `1px solid rgba(20,17,13,0.05~0.06)`(불투명도 5~6%)라 거의 흰 카드 위에서 안 보인다. 게다가 ink 베이스가 `rgba(20,17,13,…)`(현재 ink)와 `rgba(26,18,11,…)`(예전 ink 잔재)로 섞여 있다.

**변경 1 — divider 토큰 신설** ([colors_and_type.css](frontend/app/src/assets/colors_and_type.css), surface 토큰 블록 아래에 추가):
```css
/* ===== Divider (1px 줄 구분선) ===== */
--color-divider:        rgba(20, 17, 13, 0.11);  /* 기존 0.05~0.06의 약 2배 — 카드 안 행 구분 */
--color-divider-strong: rgba(20, 17, 13, 0.16);  /* 강조 구분(섹션 헤더 밑 등, 필요 시) */
```

**변경 2 — 흩어진 1px 줄 구분선 하드코딩을 토큰으로 교체**

대상: `border-top`/`border-bottom`/`border`에 hairline으로 쓰인 다음 값들을 `var(--color-divider)`로 교체.
- `rgba(20, 17, 13, 0.04 | 0.05 | 0.06)` (border 용도)
- `rgba(26, 18, 11, 0.05 | 0.06)` (border 용도, 예전 ink 잔재)

확인된 위치(참고 — Codex가 직접 grep해 누락 없이):
- [mypage.css](frontend/app/src/assets/mypage.css): 265, 290, 332, 969, 1086
- [flows.css](frontend/app/src/assets/flows.css): 88, 173, 208, 236, 969, 1019, 1058 (787의 `1px dashed 0.12`는 점선 의도 — **제외**)
- [main.css](frontend/app/src/assets/main.css): 33, 335, 589, 621 (헤더/리스트 행 구분)
- [notify.css](frontend/app/src/assets/notify.css): 12, 101, 127, 197, 225, 245
- [write.css](frontend/app/src/assets/write.css): 403, 446, 576 (142의 `8px solid canvas-soft` 블록 갭은 **제외**)
- [detail.css](frontend/app/src/assets/detail.css): 26, 161, 229 (`.topbar` border-bottom 포함 — 헤더 구분선도 같이 또렷해짐)

> ⚠️ **divider 아닌 것 교체 금지**: `background`·오버레이·hover·로딩 스피너에 쓰인 `rgba(...)`는 손대지 말 것. 예) [main.css:162](frontend/app/src/assets/main.css#L162) `.search-clear:hover` background, [main.css:358·668](frontend/app/src/assets/main.css#L358) 오버레이 `rgba(...,0.5/0.4)`, [main.css:556](frontend/app/src/assets/main.css#L556) 스피너 `border 2px 0.25`, [detail.css:93·112·148](frontend/app/src/assets/detail.css#L93) 이미지 위 칩/그림자, [main.css:19·232·234](frontend/app/src/assets/main.css#L19) box-shadow. **`border-top`/`border-bottom`의 1px hairline만** 교체.

> 블록 갭(`8px/4px solid var(--color-canvas-soft)`)은 그대로 둔다 — 카드끼리 구분용이고 T01로 이미 진해짐.

**완료 기준**:
- [ ] `--color-divider`, `--color-divider-strong` 토큰 추가.
- [ ] 카드 안 리스트 행 구분선이 또렷이 보임(마이페이지 메뉴/거래 행, 입찰 내역, 알림 행 등).
- [ ] `rgba(26,18,11,…)` border 잔재가 `var(--color-divider)`로 통일됨(ink 베이스 일원화).
- [ ] background/오버레이/hover/그림자/스피너용 rgba는 변경되지 않음.
- [ ] `8px/4px solid canvas-soft` 블록 갭·`1px dashed 0.12` 점선은 그대로.

---

## 2. 검증 시나리오 (Codex 자가 확인 — 브라우저 자동 다크 끈 상태)

1. `npm run dev` → 메인(나눔터): 게시글 카드/섹션이 배경과 분리돼 보임. 게시글 행 사이 구분선이 보임.
2. 게시글 상세: 정보 카드들이 배경 위에 뜸. 카드 내부 행 구분 또렷.
3. 마이페이지: 묶음 카드(거래 요약/메뉴 등) 경계 또렷 + 메뉴/리스트 행 구분선 보임.
4. 채팅 목록 / 알림: 행 구분선이 또렷.
5. 입찰 내역(BidHistory): 행 구분선 보임.
6. 전체적으로 톤이 차가운 회색(누렇지 않음), 카드는 깨끗한 흰색 인상 유지. 구분선이 과하게 진해 표처럼 보이지 않음(은은하되 보임).

---

## 3. 작업량 추정
- T01: 단일 CSS 파일, 토큰 2줄 + `.card` 1줄.
- T02: divider 토큰 2줄 + 6개 CSS 파일의 hairline border 값 토큰 치환(~25곳).
- 빌드/타입 영향 없음. **S (~15분 + 시각 회귀 확인).**

## 4. 후속 후보 (이번 범위 아님)
- `main.css`의 하드코딩 `#e5e5e7` border들을 `--color-border` 토큰으로 통일.
- 정식 다크모드(`[data-theme="dark"]` + 토큰 오버라이드) 도입.
- surface 토큰을 elevation 스케일(`--surface-0/1/2`)로 체계화.
