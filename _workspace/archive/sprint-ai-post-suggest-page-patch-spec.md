# Sprint AI-2 패치 스펙 — 잔여 4건 완료 (itemName · 가격 휴리스틱 · normalizePrices · 상세 줄바꿈)

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 선행: `_workspace/sprint-ai-post-suggest-page-spec.md` (AI-2). 그 스펙의 대부분은 **이미 구현 완료**. 이 패치는 **남은 4건만** 정밀 델타로 처리한다.
> 한 줄 요약: (1) `itemName`(상품명/품목) 필드를 전 구간에 추가, (2) `OpenAiCodexClient` 가격 추천 휴리스틱 프롬프트 강화, (3) `AiSuggestionService` 가격 보정 `normalizePrices` 추가, (4) 게시글 상세 화면 줄바꿈(`white-space: pre-line`).

> **현재 코드 상태(검증 완료)** — 아래는 *이미 되어 있음*, 건드리지 말 것:
> - anthropic 제거(`AnthropicClaudeClient` 삭제·`AiProperties` 정리·yaml `${AI_API_KEY:${OPENAI_API_KEY:}}`) ✅
> - 진입 가드(WriteAuction/WriteDonation `startAiDraft`+`canSuggest`+라우팅) ✅
> - 전용 페이지/라우트/`aiDraft` store ✅
> - 이모지 설명 포맷 + 구조화 6필드 파이프라인(백엔드+프론트) ✅
> - `AiSuggestView` 미리보기 textarea 의 `white-space: pre-line` ✅ (단 **상세 화면은 누락** → 패치 4)

---

## 0. 범위

### ✅ 이 패치에서 구현
1. **itemName(상품명/품목) 필드** — `SuggestionRequest.Details` / `AiSuggestionService` / `AiPostController` / `OpenAiCodexClient`(userText·systemPrompt) / `MockClaudeClient` / `AiSuggestView.vue` / `useAiSuggestion` / `aiSuggestion.ts` 전 구간.
2. **가격 추천 휴리스틱** — `OpenAiCodexClient.systemPrompt()` `[가격(원)]` 블록을 감가표·시작가≈시세60% 로 강화.
3. **`normalizePrices`** — `AiSuggestionService` 가격 보정(100원 반올림·최소 갭·나눔 null)을 전용 메서드로 분리·강화.
4. **상세 화면 줄바꿈** — `PostDetailView.vue` `.detail-description` 에 `white-space: pre-line`.
5. **미리보기 모달 팝업** — `AiSuggestView.vue` 미리보기 + [취소]/[이 내용으로 작성]를 **모달 팝업**(fade in/out + 배경 dim)으로 전환. [취소]/배경클릭은 "미리보기 닫고 입력 단계 복귀"(페이지 이탈은 상단 ←).
6. **추천가 부족 안내(P6)** — 경매인데 추천 시작가/즉시구매가가 비면, 가격칸은 빈칸 유지 + **굵은 빨간색 "정보 부족, 직접 입력" 메시지**를 모달에 노출.

### ❌ 하지 말 것
- `OpenAiCodexClient` 호출 구조(`/v1/responses`·`json_schema`·`input_image`) 변경 금지 — 프롬프트·userText 텍스트만.
- 응답 DTO(`AiPostSuggestionResponse`)·`json_schema` 필드 구조 변경 금지(가격은 (C) 방식 유지).
- DB/Flyway/`PostService.create`/`POST /api/posts` 변경 금지(stateless).
- 신규 ErrorCode·라이브러리 금지.
- itemName 은 **optional** 유지(필수 강제 아님). 프론트에서만 "맨 위·권장" 으로 노출.

---

## 1. 패치 P1 — itemName(상품명/품목) 전 구간 추가

식별 1순위 앵커. 모든 필드와 동일하게 optional, 프론트에서만 맨 위 + "권장".

### P1-a: `SuggestionRequest.Details` — 첫 필드로 추가
**파일**: `src/main/java/com/ssafy/nanum/ai/client/dto/SuggestionRequest.java`
```java
public record Details(
    String itemName,        // 상품명/품목 (식별 1순위 앵커)
    String usedPeriod,
    String condition,
    String defects,
    String accessories,
    String purchasePrice,
    String tradeMethod
) {}
```

### P1-b: `AiSuggestionService` — 시그니처·정규화·상수
**파일**: `src/main/java/com/ssafy/nanum/ai/service/AiSuggestionService.java`
- 상수 추가: `private static final int MAX_ITEM_NAME_LENGTH = 100;`
- `suggest(...)` 시그니처에 `String itemName` 을 **`keywords` 다음, `usedPeriod` 앞**에 추가:
  ```java
  public AiPostSuggestionResponse suggest(
      Long memberId,
      List<MultipartFile> images,
      String keywords,
      String itemName,
      String usedPeriod, String condition, String defects,
      String accessories, String purchasePrice, String tradeMethod) { ... }
  ```
- `new SuggestionRequest.Details(...)` 첫 인자로 `normalize(itemName, MAX_ITEM_NAME_LENGTH)` 추가.

### P1-c: `AiPostController` — multipart part 추가
**파일**: `src/main/java/com/ssafy/nanum/ai/controller/AiPostController.java`
- `keywords` 다음에:
  ```java
  @RequestPart(value = "itemName", required = false) String itemName,
  ```
- 서비스 호출 인자에도 `keywords` 다음에 `itemName` 전달(시그니처 순서 일치).

### P1-d: `OpenAiCodexClient` — userText + systemPrompt
**파일**: `src/main/java/com/ssafy/nanum/ai/client/OpenAiCodexClient.java`
- `userText(...)`: `addLine` 목록 **맨 앞**에 추가(다른 항목보다 먼저):
  ```java
  addLine(lines, "상품명/품목", details == null ? null : details.itemName());
  ```
- `systemPrompt()`: `[제목]` 줄 위(또는 [category] 위)에 식별 지침 1줄 추가:
  ```
  [식별] '상품명/품목'이 주어지면 그것을 1순위 단서로 삼아 제목·카테고리·trade_type을 정한다(사용자가 명시한 품목을 사진보다 우선 신뢰). 비어 있으면 사진으로 식별한다.
  ```

### P1-e: `MockClaudeClient` — 더미 제목에 반영(선택, 가벼움)
**파일**: `src/main/java/com/ssafy/nanum/ai/client/MockClaudeClient.java`
- `details.itemName()` 이 있으면 제목/요약 첫 줄에 활용(없으면 기존 `keywords` 로직 유지). 컴파일만 깨지지 않으면 무방.

### P1-f: 프론트 타입 — `AiSuggestionInput`
**파일**: `frontend/app/src/types/aiSuggestion.ts`
```ts
export interface AiSuggestionInput {
  itemName?: string
  usedPeriod?: string
  // ...기존 동일
}
```

### P1-g: 프론트 composable — `useAiSuggestion`
**파일**: `frontend/app/src/composables/useAiSuggestion.ts`
- `appendIfPresent(form, 'usedPeriod', ...)` **위에** 추가:
  ```ts
  appendIfPresent(form, 'itemName', input.itemName)
  ```

### P1-h: 프론트 store — `aiDraft.ts`
**파일**: `frontend/app/src/stores/aiDraft.ts`
- `emptyInput()` 에 `itemName: ''` 를 **맨 앞**에 추가.

### P1-i: 프론트 화면 — `AiSuggestView.vue`
**파일**: `frontend/app/src/views/AiSuggestView.vue`
- `input` reactive 에 `itemName: draftStore.input.itemName ?? ''` 를 **맨 앞**에 추가.
- 입력 폼 "상품 정보" 섹션 **맨 위 첫 field 로** 추가(사용 기간 field 위):
  ```html
  <div class="field">
    <label class="field__label" for="ai-item-name">상품명 / 품목 <span class="field__hint">권장</span></label>
    <input id="ai-item-name" v-model="input.itemName" class="field__input" maxlength="100"
           placeholder="예: 노트북, 아이패드, 애플펜슬" />
  </div>
  ```
  (`field__hint` 스타일 없으면 인라인 또는 기존 `form-section__hint` 류 재사용 — 새 색상 토큰 발명 금지.)

**P1 완료 기준**
- [ ] itemName 비워도(기존처럼) 정상 동작.
- [ ] itemName 입력 시 user content `[상품 정보]` 맨 위 줄로 전달되고 제목/카테고리에 반영(수동 1회 확인).
- [ ] 프론트 폼 맨 위에 "상품명/품목(권장)" 필드 노출.
- [ ] `./gradlew build` 및 프론트 `type-check` 통과(시그니처/타입 정합).

---

## 2. 패치 P2 — 가격 추천 휴리스틱 (`OpenAiCodexClient.systemPrompt`)

**파일**: `src/main/java/com/ssafy/nanum/ai/client/OpenAiCodexClient.java`
**현재**: `[가격(원)] 한국 중고시세 추정. start_price < buy_now_price. 모르면 null.` (단순)
**변경**: `[가격(원)]` 블록을 아래로 교체(감가표 + 시작가/즉시구매가 비율). 방식 (C) — LLM이 두 값 직접 반환, 서버가 보정.
```
[가격(원) — 경매(AUCTION)일 때만, 나눔이면 둘 다 null]
1) 공정 시세(V)를 추정한다. '구매한 가격'이 있으면 그것을 앵커로 상태·사용기간·하자로 감가한다:
   - 새상품급(S) 80~90% / 사용감 적음(A) 60~75% / 사용감 보통(B) 45~60% / 사용감 많음(C) 30~45% (구매가 대비)
   - 하자가 있으면 추가 차감, 인기·품귀 모델이면 소폭 상향.
   - 구매가가 없으면 사진과 카테고리로 한국 중고시세를 직접 추정한다(확신 낮으면 보수적으로).
2) suggested_buy_now_price ≈ V (시세 상한, V의 1.0~1.1배).
   suggested_start_price ≈ V의 약 60%(0.5~0.7배) — 입찰을 유도하기 위해 낮게 잡는다.
3) start_price < buy_now_price 를 항상 지킨다. 추정이 어려우면 해당 값 null.
4) '구매한 가격'은 가격 추정의 내부 참고로만 쓴다. 설명 본문(description)에는 판매가/희망가로 절대 쓰지 않는다.
※ 100원 단위 반올림·최소 갭 등 최종 보정은 서버가 하므로, 대략적인 추천값만 제시한다.
```
> 호출 구조·`json_schema`·`description` 포맷 규칙은 그대로. 이 블록 텍스트만 교체.

**P2 완료 기준**
- [ ] 구매가 입력 시 감가 방향으로 추천가가 움직임(수동 1회 확인).
- [ ] 시작가 < 즉시구매가 유지, 시작가가 즉시구매가보다 눈에 띄게 낮음.

---

## 3. 패치 P3 — `normalizePrices` (가격 보정 분리·강화)

**파일**: `src/main/java/com/ssafy/nanum/ai/service/AiSuggestionService.java`
**현재**: `sanitize(...)` 안에서 `positiveOrNull` + `buyNow <= start → null` 만 처리.
**변경**: 가격 보정을 **전용 메서드 `normalizePrices`** 로 분리하고 아래 규칙 강화. `sanitize` 는 이 메서드를 호출하도록.
- **입력**: LLM 이 준 `startPrice`, `buyNowPrice`, 그리고 `tradeType`.
- **규칙**:
  1. `tradeType == "DONATION"` → 둘 다 null 반환(즉시 종료).
  2. `positiveOrNull` (음수·0 → null).
  3. 각 값 **100원 단위 반올림**. 값 ≥ 100,000 이면 1,000원 단위로 추가 반올림(`Math.round(v/1000.0)*1000`).
  4. 둘 다 있으면 **최소 갭 보장**: `buyNow < start * 1.2` 이면 `buyNow = null`(또는 `start` 기준 상향 — 단순화 위해 null 권장).
  5. `start >= buyNow` 잔여 케이스도 `buyNow = null`.
- **호출 위치**: `sanitize` 가 `validTradeType(result.tradeType())` 결정 후, 그 tradeType 으로 `normalizePrices(start, buyNow, tradeType)` 호출 → 결과를 `SuggestionResult` 에 반영.
- **예시 시그니처**:
  ```java
  private long[] normalizePrices(Long start, Long buyNow, String tradeType) { ... }
  // 또는 record/배열로 (start,buyNow) 반환. null 표현 위해 Long[] 권장.
  ```
- **확장 메모(주석)**: 후속 (B) 하이브리드 전환 시 이 메서드만 교체하면 되도록 가격 로직을 여기 한 곳에 모은다(컨트롤러·DTO·프론트 불변).

**P3 완료 기준**
- [ ] 추천가가 항상 100원 단위(≥10만이면 1,000원 단위).
- [ ] 나눔 추천 시 두 가격 null.
- [ ] 시작가/즉시구매가 최소 갭(즉시구매가 ≥ 시작가×1.2) 미달 시 즉시구매가 null.
- [ ] 가격 보정이 `normalizePrices` 한 메서드에 모임.

---

## 4. 패치 P4 — 게시글 상세 줄바꿈

**파일**: `frontend/app/src/views/PostDetailView.vue`
**현재**: [line 230] `<p class="detail-description">{{ post.content }}</p>` — `.detail-description` 에 `white-space` 규칙이 **없어 줄바꿈/이모지 섹션이 한 줄로 뭉개짐**.
**변경**: `.detail-description` 스타일에 추가(없으면 신규 selector):
```css
.detail-description {
  white-space: pre-line;   /* 연속 공백은 접되 \n 줄바꿈은 보존 */
  word-break: break-word;
}
```
> `AuctionDetailView` 는 설명을 직접 렌더하지 않고 PostDetailView 로 링크하므로(`게시글 보기 ›`) **PostDetailView 한 곳만** 고치면 경매/나눔 모두 커버.

**P4 완료 기준**
- [ ] 상세 화면에서 이모지 섹션 줄바꿈이 그대로 보임.
- [ ] 기존 단문 설명도 깨지지 않음.

---

## 4b. 패치 P5 — 미리보기를 모달 팝업으로 (`AiSuggestView.vue`)

**파일**: `frontend/app/src/views/AiSuggestView.vue`
**현재 문제**:
- 미리보기가 입력 폼 **아래 인라인 섹션**으로 붙고, 하단 [취소]/[이 내용으로 작성] 바가 **항상 노출 + 스크롤에 따라 함께 움직임** → 산만하고 단계 구분이 약함.
- [취소]가 `goBack()` 으로 **페이지를 이탈** → 미리보기만 닫는 동작이 아님.

**변경 — 미리보기를 모달 팝업으로 (fade in/out + 배경 dim)**:
1. **미리보기 섹션 + 하단 바를 하나의 모달**(오버레이)로 옮긴다. [작성] 성공 시 모달이 **서서히 나타나고**, 배경은 살짝 어둡게(dim) 처리. 닫힐 때 **서서히 사라진다**.
2. **표시 제어 상태**: `const showPreview = ref(false)`. `generate()` 성공 직후 `showPreview.value = true`. (기존 `hasPreview` 대신/병행 — 모달 가시성은 `showPreview` 로.)
3. **fade in/out**: Vue `<Transition name="ai-modal">` 로 감싸고 CSS 로 `opacity`(+ 약간의 `translateY`/`scale`) 전환. 예:
   ```html
   <Transition name="ai-modal">
     <div v-if="showPreview" class="ai-modal" @click.self="discardPreview">
       <div class="ai-modal__panel">
         <!-- 제목 / 설명(textarea, white-space: pre-line) / 카테고리 / 추천 거래방식 -->
         <!-- 경매면: 추천 시작가 / 추천 즉시구매가 + (없을 때) 정보부족 메시지 (P6) -->
         <div class="ai-modal__actions">
           <button class="ai-modal__cancel" @click="discardPreview">취소</button>
           <button class="ai-modal__confirm" :disabled="!canUseDraft" @click="useDraft">이 내용으로 작성</button>
         </div>
       </div>
     </div>
   </Transition>
   ```
   ```css
   .ai-modal { position: fixed; inset: 0; display: flex; align-items: center; justify-content: center;
     background: rgba(0,0,0,.45); z-index: 50; padding: 20px; }
   .ai-modal__panel { width: 100%; max-width: 420px; max-height: 86vh; overflow-y: auto;
     background: var(--color-canvas); border-radius: 18px; padding: 20px; }
   .ai-modal-enter-active, .ai-modal-leave-active { transition: opacity .22s ease; }
   .ai-modal-enter-from, .ai-modal-leave-to { opacity: 0; }
   .ai-modal-enter-active .ai-modal__panel, .ai-modal-leave-active .ai-modal__panel { transition: transform .22s ease; }
   .ai-modal-enter-from .ai-modal__panel, .ai-modal-leave-to .ai-modal__panel { transform: translateY(12px) scale(.98); }
   ```
   (색상은 Wise DS 토큰만. dim 은 `rgba(0,0,0,.45)` 정도.)
4. **[취소] = `discardPreview()`** — 모달을 닫고(`showPreview=false`) 미리보기/결과 상태 초기화, 입력 단계로 복귀(페이지 이탈 아님):
   ```ts
   function discardPreview() {
     showPreview.value = false
     preview.title = ''; preview.description = ''
     preview.suggestedStartPrice = ''; preview.suggestedBuyNowPrice = ''
     draftStore.clearResult()   // store 에 clearResult 액션 신설(result=null; draft=null)
   }
   ```
   - 배경(dim 영역) 클릭(`@click.self`)으로도 닫힘 = 취소와 동일.
5. **페이지 이탈은 상단 ← (`goBack`)** 가 담당(기존 유지).
6. 모달 열려 있는 동안 배경 스크롤은 막아도 좋음(선택, `overflow:hidden` body — 필수 아님).

> 기존 인라인 `<section v-if="hasPreview">` 미리보기 + 하단 `submit-bar` 마크업은 **제거하고 모달로 이전**. 입력 폼 섹션과 [작성] 버튼은 그대로 페이지에 남는다.

**P5 완료 기준**
- [ ] [작성] 성공 시 미리보기가 **모달 팝업**으로 fade-in, 배경 dim.
- [ ] [취소] 또는 배경 클릭 시 fade-out 후 닫히고 입력 단계 복귀(페이지 이탈 아님).
- [ ] [이 내용으로 작성] → 글쓰기 폼 prefill 후 복귀.
- [ ] 모달 내 설명 textarea 줄바꿈 보존(`white-space: pre-line`).

---

## 4c. 패치 P6 — 추천가 부족 안내 (모달 내, 경매 한정)

**파일**: `frontend/app/src/views/AiSuggestView.vue`
**요구**: 경매(`tradeType=AUCTION`)인데 AI가 **추천 시작가/즉시구매가를 못 준 경우**(null → 빈 문자열), 가격 입력칸은 **빈칸 그대로 두되**, 그 아래에 **"추천 가격을 제공하기에 정보가 부족해요. 직접 입력해 주세요." 메시지를 굵은 빨간색으로** 노출.
**구현 내용**:
- 모달의 경매 가격 그리드 아래에 조건부 메시지:
  ```html
  <p v-if="showPriceHint" class="ai-modal__price-hint">
    추천 가격을 제공하기에 정보가 부족해요. 직접 입력해 주세요.
  </p>
  ```
  ```ts
  const showPriceHint = computed(() =>
    draftStore.tradeType === 'auction'
    && (!preview.suggestedStartPrice.trim() || !preview.suggestedBuyNowPrice.trim()))
  ```
  ```css
  .ai-modal__price-hint { margin-top: 8px; color: var(--color-danger, #d92d20); font-weight: 800; font-size: 13px; }
  ```
  (Wise DS 에 위험/경고 색 토큰이 있으면 그것을, 없으면 위 fallback. 새 토큰 발명 금지 — 기존 에러/위험 색 재사용.)
- 메시지가 떠도 가격칸은 비운 채로 두어 사용자가 직접 입력 가능(자동 0 채움 금지).

**P6 완료 기준**
- [ ] 경매 + 추천가 비어있음 → 굵은 빨강 안내 노출, 가격칸은 빈 채.
- [ ] 나눔이거나 추천가가 채워진 경우 → 메시지 미노출.

---

## 5. 검증 (Codex 완료 기준)
- [ ] `./gradlew build` 통과 + 프론트 `npm run type-check` 통과.
- [ ] `provider=mock`(키 없음): itemName 포함/미포함 모두 `POST /api/posts/ai-suggestions` 200, `generated=false`.
- [ ] `provider=openai`(GMS): itemName="아이패드" + 구매가 입력 → 제목/카테고리에 아이패드 반영, 추천 시작가 < 즉시구매가(둘 다 100원 단위), description 이모지 포맷 유지.
- [ ] 경매 추천가 100원 단위·갭 보장, 나눔 추천가 null.
- [ ] 프론트: AI 자동작성 페이지 **맨 위에 상품명/품목(권장)** 필드 노출, 입력→[작성]→미리보기→[이 내용으로 작성]→글쓰기 prefill 정상.
- [ ] **게시글 상세 화면에서 설명 줄바꿈/이모지 섹션이 보임**(P4).
- [ ] **모달 팝업**(P5): [작성] 시 미리보기가 fade-in 모달(배경 dim)로 등장 → [취소]/배경클릭 시 fade-out 후 입력 단계 복귀 → [이 내용으로 작성] 시 글쓰기 prefill.
- [ ] **추천가 부족 안내**(P6): 경매 + 추천가 빈칸 → 굵은 빨강 안내 노출, 가격칸은 빈 채(자동 0 금지).
- [ ] 응답·로그에 API 키·프롬프트 원문 없음.

> 리뷰는 별도 패스(`nanum-review`). 머지 후 `docs/code-graph.md` `ai` 도메인 앵커(itemName 필드·가격 보정) 갱신, 체크리스트 짝 파일 동기화.
