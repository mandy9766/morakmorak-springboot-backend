# Sprint AI-4 스펙 — 미리보기 모달 라벨/가격 표시 정리

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 선행: `_workspace/sprint-ai-post-suggest-page-patch-spec.md`(패치 P5 모달 + P6 추천가 안내). **이 스프린트는 패치 P5/P6 이후** 적용한다(모달이 먼저 있어야 함).
> 대상: `frontend/app/src/views/AiSuggestView.vue` 미리보기 **모달 내부**만. 백엔드·API·스키마 변경 없음.
> 한 줄 요약: 미리보기 모달의 라벨에서 "추천" 접두어를 떼고(거래 방식 / 시작가 / 즉시구매가), 가격은 **AI 추천값이 있으면 "추천 시작가 : 10,000원" 힌트로 보여주고 입력칸에 프리필**, **없으면 입력칸 placeholder "직접 입력"** 으로 표시한다.

---

## 0. 범위

### ✅ 구현
1. 모달 라벨 변경: `추천 거래 방식` → **거래 방식**, `추천 시작가` → **시작가**, `추천 즉시구매가` → **즉시구매가**.
2. 가격 필드별 표시:
   - AI 추천값 **있음** → 입력칸 프리필 + 그 위/아래에 `추천 시작가 : 10,000원`(천단위 콤마) 힌트 텍스트.
   - AI 추천값 **없음** → 입력칸 빈칸 + placeholder `직접 입력`.
3. 패치 P6(추천가 부족 굵은 빨강 메시지)와 정합 — 아래 §3 참조.

### ❌ 하지 말 것
- 백엔드/`json_schema`/`normalizePrices`/응답 DTO 변경 금지(표시만 바꿈).
- 가격 입력칸을 **읽기 전용으로 만들지 말 것** — 사용자가 추천값을 덮어쓸 수 있어야 함(편집 가능 유지).
- 추천값 없을 때 0 등 자동 채움 금지(빈칸 유지).
- 새 색상 토큰 발명 금지(Wise DS 토큰 재사용).

---

## 1. 태스크 — T01: 라벨에서 "추천" 제거

**파일**: `frontend/app/src/views/AiSuggestView.vue` (미리보기 모달, 패치 P5 로 옮겨진 영역)
- `추천 거래 방식` → `거래 방식` (경매/나눔 select 라벨).
- `추천 시작가` → `시작가`.
- `추천 즉시구매가` → `즉시구매가`.
> 참고: 현재 인라인 미리보기 코드 기준 라벨 위치 — `추천 거래 방식`(tradeType select), `추천 시작가`/`추천 즉시구매가`(가격 input). 패치 P5 적용 후엔 모달 내부에 있다. 라벨 텍스트만 교체.

**완료 기준**
- [ ] 모달에 "추천" 접두어 없는 라벨(거래 방식 / 시작가 / 즉시구매가) 노출.

---

## 2. 태스크 — T02: 가격 필드별 추천값/직접입력 표시

**파일**: `frontend/app/src/views/AiSuggestView.vue`
**대상**: 경매(`tradeType=AUCTION`)일 때만 보이는 가격 그리드(시작가 / 즉시구매가).

**구현 내용** (각 가격 필드에 동일 패턴):
- 입력칸은 **편집 가능**하게 유지. AI 추천값이 있으면 그 값으로 프리필(기존 동작 유지).
- **추천값 있음**: 입력칸 위(또는 아래)에 힌트 라인 노출 — `추천 시작가 : 10,000원` (천단위 콤마 + `원`).
- **추천값 없음**: 입력칸 `placeholder="직접 입력"`, 힌트 라인은 숨김.
- 천단위 콤마 포맷 헬퍼 사용(예: `Number(v).toLocaleString('ko-KR')`).

**마크업 예시**:
```html
<div class="field">
  <label class="field__label" for="ai-preview-start">시작가</label>
  <input id="ai-preview-start" v-model="preview.suggestedStartPrice" class="field__input"
         inputmode="numeric" placeholder="직접 입력" />
  <p v-if="hasStartRec" class="ai-modal__price-rec">추천 시작가 : {{ startRecLabel }}</p>
</div>
<div class="field">
  <label class="field__label" for="ai-preview-buy-now">즉시구매가</label>
  <input id="ai-preview-buy-now" v-model="preview.suggestedBuyNowPrice" class="field__input"
         inputmode="numeric" placeholder="직접 입력" />
  <p v-if="hasBuyNowRec" class="ai-modal__price-rec">추천 즉시구매가 : {{ buyNowRecLabel }}</p>
</div>
```
**computed (추천 원본값 기준)**:
- 추천 힌트는 **AI 가 준 원본 추천값**(`draftStore.result?.suggestedStartPrice` 등) 기준으로 표시 → 사용자가 입력칸을 고쳐도 "AI 추천은 얼마였는지" 가 남는다.
  ```ts
  const startRec = computed(() => draftStore.result?.suggestedStartPrice ?? null)
  const buyNowRec = computed(() => draftStore.result?.suggestedBuyNowPrice ?? null)
  const hasStartRec = computed(() => startRec.value != null)
  const hasBuyNowRec = computed(() => buyNowRec.value != null)
  const startRecLabel = computed(() => startRec.value != null ? `${startRec.value.toLocaleString('ko-KR')}원` : '')
  const buyNowRecLabel = computed(() => buyNowRec.value != null ? `${buyNowRec.value.toLocaleString('ko-KR')}원` : '')
  ```
  (`draftStore.result` 가 원본 `AiPostSuggestion`. 없으면 `preview.suggestedStartPrice` 비어있음 기준으로 fallback 해도 됨.)
```css
.ai-modal__price-rec { margin-top: 6px; color: var(--color-mute); font-size: 12px; font-weight: 700; }
```

**완료 기준**
- [ ] 추천값 있는 가격칸: 프리필 + `추천 시작가 : 10,000원` 힌트(콤마) 노출.
- [ ] 추천값 없는 가격칸: 빈칸 + placeholder `직접 입력`.
- [ ] 입력칸 편집 가능(추천값 덮어쓰기 가능), 자동 0 채움 없음.

---

## 3. 패치 P6 정합 (추천가 부족 메시지)

- P6 의 **굵은 빨강 "추천 가격을 제공하기에 정보가 부족해요. 직접 입력해 주세요."** 메시지는 **시작가·즉시구매가 둘 다 추천값이 없을 때**(AI 가 가격을 전혀 못 줌) 모달 가격 영역 아래에 유지한다.
- 한쪽만 추천값이 있는 경우엔 P6 메시지는 띄우지 않고, 없는 쪽 칸의 `직접 입력` placeholder(T02)로 안내한다.
  ```ts
  // P6 메시지: 둘 다 추천 없음일 때만
  const showPriceHint = computed(() =>
    draftStore.tradeType === 'auction' && !hasStartRec.value && !hasBuyNowRec.value)
  ```
> 즉, "둘 다 없음 → 빨강 안내(P6)", "일부 없음 → 해당 칸 직접 입력(T02)", "있음 → 추천 힌트(T02)" 로 역할이 갈린다.

**완료 기준**
- [ ] 둘 다 추천 없음 → P6 빨강 메시지 노출.
- [ ] 일부만 없음 → 빨강 메시지 없이 없는 칸만 `직접 입력`.

---

## 4. 검증 (Codex 완료 기준)
- [ ] 프론트 `type-check` 통과.
- [ ] 라벨이 "거래 방식 / 시작가 / 즉시구매가"(추천 접두어 없음).
- [ ] 추천가 있는 경우: 프리필 + `추천 시작가 : 10,000원` 힌트(콤마).
- [ ] 추천가 없는 경우: 빈칸 + `직접 입력` placeholder.
- [ ] 둘 다 없을 때만 P6 빨강 "정보 부족" 메시지.
- [ ] 가격칸 편집 가능, 자동 0 채움 없음.

> 리뷰는 별도 패스(`nanum-review`). 프론트 표시 변경만이므로 `docs/code-graph.md` 배선 갱신 불필요.
