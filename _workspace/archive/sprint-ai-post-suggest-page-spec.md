# Sprint AI-2 구현 스펙 — AI 자동작성 전용 페이지 + 구조화 입력 + 설명 포맷 강화 (OpenAI/GMS 단일화)

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 선행: `_workspace/archive/sprint-ai-post-suggest-spec.md` (AI-1, 이미 구현 완료). **이 스펙은 변경분 중심**이며 AI-1 의 인프라(클라이언트 추상화·`@ConditionalOnProperty` 폴백·stateless 정책)는 그대로 계승한다.
> 대상: 백엔드 `ai` 도메인 — **anthropic 경로 제거(OpenAI/GMS 단일화)** + 요청 계약 구조화 + 프롬프트 강화 / 프론트 — 진입 가드 + AI 자동작성 전용 페이지 신설 + 미리보기/수정/prefill 복귀 + 상세화면 줄바꿈
> 한 줄 요약: 실제 운영 경로는 **SSAFY GMS 게이트웨이 = `provider=openai`(gpt-4o, `OpenAiCodexClient`, `/v1/responses`)** 단일. anthropic 경로는 안 쓰므로 삭제하고, mock 은 안전망으로 유지한다. "AI로 자동작성" 버튼은 **사진 1장 이상일 때만** 누를 수 있고, 별도 페이지에서 **7개 구조화 입력**을 받아 LLM 에 전달하며, description 을 **이모지 섹션 고정 포맷**으로 생성한다. 결과는 미리보기·수정 후 글쓰기 폼에 prefill 하고 복귀한다.

---

## 0. 범위 — 반드시 지킬 것

### ✅ 이 스펙에서 구현 (AI-1 대비 변경/추가분)
- 백엔드: **anthropic 경로 제거** — `AnthropicClaudeClient` 삭제 + `AiProperties` anthropic 분기 정리 + `application.yaml` api-key 폴백 체인에서 `ANTHROPIC_API_KEY` 제거. **남는 클라이언트는 `OpenAiCodexClient`(provider=openai, GMS) + `MockClaudeClient`(폴백/안전망) 둘뿐.**
- 백엔드: `/api/posts/ai-suggestions` 요청 계약을 단일 `keywords` 자유텍스트 → **7개 구조화 필드(`details`)** 로 교체(병행). 구조화 값은 전부 **user content** 로만 LLM 에 전달.
- 백엔드: `OpenAiCodexClient` 시스템 프롬프트 강화 — description 을 **이모지 섹션 고정 포맷**(요약 1문장 + `📦 상태 정보`/`🎁 구성품`/`💰 구매가`/`🤝 거래 방식` + 판매사유 1줄)으로 생성. 빈 항목 섹션 통째 생략, 환각 금지, 가격 문구 제한. **호출 방식(`/v1/responses` 엔드포인트·이미지 블록·`json_schema` 구조화 출력)은 그대로 두고 프롬프트·user content 만 변경.**
- 프론트: 글쓰기 화면의 "AI로 자동작성" 버튼을 **사진 0장이면 차단**(비활성 + 안내), 1장 이상일 때만 **AI 자동작성 전용 페이지**로 진입.
- 프론트: AI 자동작성 전용 페이지(View + 라우트) 신설 — 7개 구조화 입력 폼(전부 optional) → [작성] → AI 호출 → 결과 **미리보기 + 수정 가능** → [이 내용으로 작성] → 글쓰기 폼 prefill 후 복귀.
- 프론트: `generated=false`(Mock/폴백) 면 "데모 추정" 라벨.
- 프론트: 게시글 상세 화면에서 description 의 줄바꿈이 보이도록 `white-space: pre-line` 적용.

### ❌ 이 스펙에서 하지 말 것
- **DB 저장/Flyway/테이블 변경 금지** — AI-1 그대로 stateless 유지.
- **`POST /api/posts` 계약·`PostService.create` 수정 금지** — AI 추천은 등록 이전 단계.
- **신규 라이브러리 도입 금지** — `RestClient` 직접 호출 유지.
- **`OpenAiCodexClient` 호출 방식 재작성 금지** — `/v1/responses` + `json_schema` strict + `input_image` 가 GMS 에서 정상 동작 중. 엔드포인트·요청바디 구조·이미지/출력 스키마는 건드리지 말고 **프롬프트와 user content 텍스트만** 바꾼다.
- **`MockClaudeClient` 삭제 금지** — `application.yaml` 기본값이 `provider: mock` 이라, 환경변수 없는 부팅(로컬/CI/키 없는 데모)에서 켜질 빈이 사라지면 주입/부팅 실패. 안전망으로 유지.
- API 키·프롬프트 원문을 로그/응답에 노출 금지.
- 비동기/스트리밍/대화 히스토리 없음.
- **설명 본문에 "정가"·"판매가"·"희망가" 문구 절대 금지** — 실제 판매금액은 시작가/즉시구매가 입력란 담당. "구매한 가격"만 `💰 구매가` 섹션에 표기.

### 공통 설계 (AI-1 계승)
- 인증: `@AuthMember Long memberId` 필수. 화이트리스트 아님(0장이면 백엔드도 400 `AI_IMAGE_REQUIRED`).
- 이미지 검증: MIME 화이트리스트(image/jpeg·png·webp) + 장당 5MB + 1~5장. (`AiSuggestionService.validate` 그대로)
- 에러 포맷 `{code, message, field?}`, 기존 `ErrorCode`(AI_IMAGE_REQUIRED/AI_IMAGE_TOO_MANY/AI_IMAGE_TOO_LARGE/INVALID_IMAGE_TYPE/AI_SUGGESTION_FAILED) 재사용 — **신규 ErrorCode 불필요**.
- 도메인 분류: `ai` = **단순 도메인(계층형)** — controller/service/dto + client.
- 프론트: Vue3 `<script setup lang="ts">`, Pinia, 공통 `useApi`/`useAiSuggestion` 재사용(토큰 수동부착 금지), Wise DS 토큰만 사용.

---

## 1. 목표

| 항목 | 내용 |
|---|---|
| 관련 기능 | `F-AI-01`(AI 상품 등록 도우미, AI-1) 의 후속 — provider 단일화 + 입력 구조화 + 설명 포맷 + 전용 페이지 UX |
| 관련 규칙 | 신규. 기존 R##(나눔·경매·결제)과 충돌 없음(추천만, 상태전이/잔액이동 없음) |
| 기술 제약 | Spring `RestClient`(신규 라이브러리 금지). 운영 provider = `openai`(GMS, `OpenAiCodexClient`, `/v1/responses`). mock 폴백 유지. `@ConditionalOnProperty` 그대로 |
| 도메인 분류 | **단순 도메인(계층형)** |

---

## 2. API 설계 (요청 계약 변경)

| Method | Path | Auth | Request(multipart) | Response |
|--------|------|------|---------|---------|
| POST | `/api/posts/ai-suggestions` | Bearer | `images`: List\<MultipartFile\>(1~5) + **구조화 필드 7개(전부 optional)** | `AiPostSuggestionResponse` (변경 없음) |

### 요청 — 구조화 필드 (전부 optional, 빈칸 허용)
multipart form parts. 기존 `keywords` 는 **하위호환 위해 optional 유지하되**, 아래 7개 필드를 신규 수신한다.

| part 이름 | 의미 | 라벨(프론트) | 제약 |
|---|---|---|---|
| `itemName` | **상품명/품목** (식별 1순위 앵커) | **"상품명 / 품목"** | `@Size(max=100)` (예: 노트북, 아이패드, 애플펜슬) |
| `usedPeriod` | 사용기간/구매시기 | "사용 기간 / 구매 시기" | `@Size(max=100)` |
| `condition` | 상태등급 | "상태 등급" | 셀렉트 값(아래) `@Size(max=50)` |
| `defects` | 하자유무/상세 | "하자 여부 / 상세" | `@Size(max=300)` |
| `accessories` | 구성품 | "구성품" | `@Size(max=300)` |
| `purchasePrice` | **구매한 가격** | **"구매한 가격"** | `@Size(max=30)` (문자열, 천단위 콤마 허용) |
| `tradeMethod` | 거래방식/지역 | "거래 방식 / 지역" | `@Size(max=150)` |
| `keywords` | (하위호환) 자유텍스트 | "추가 메모(선택)" | `@Size(max=200)` |

> **`itemName`(상품명/품목)**: API 레벨은 다른 필드와 동일하게 optional 이지만, **식별 정확도의 1순위 앵커**이므로 프론트에서 **맨 위 첫 필드 + "권장"** 으로 노출한다(필수 강제는 아님 — 사진만으로도 동작은 함). 제목·카테고리·trade_type 추정에 가장 강하게 반영된다.
> **`condition` 셀렉트 옵션(프론트 고정값)**: `새상품급(S급)` / `사용감 적음(A급)` / `사용감 보통(B급)` / `사용감 많음(C급)` — 값과 등급 표기를 한 문자열로 전송(예: `"사용감 적음(A급)"`). 빈 선택 허용.

### 응답 `AiPostSuggestionResponse` (record) — **변경 없음**
AI-1 그대로: `title / description / category / tradeType / suggestedStartPrice / suggestedBuyNowPrice / tags / model / generated`.
description 만 §5 포맷으로 채워져 온다(줄바꿈 plain text).

---

## 3. 태스크 목록 (백엔드)

### T01: anthropic 경로 제거 (provider 단일화 정리)
**레이어**: `ai/client` + `global/config/properties` + `resources`
**파일**:
- 삭제: `src/main/java/com/ssafy/nanum/ai/client/AnthropicClaudeClient.java`
- 수정: `src/main/java/com/ssafy/nanum/global/config/properties/AiProperties.java`
- 수정: `src/main/resources/application.yaml`
**구현 내용**:
- `AnthropicClaudeClient.java` 삭제. (운영은 GMS=openai, 폴백은 mock 으로 충분 — anthropic 미사용)
- `AiProperties` 정리:
  - `isAnthropic()`, `validateAnthropicKey()` **삭제**.
  - `resolvedBaseUrl()`: anthropic 분기 제거 → `isOpenAi()` 면 `https://api.openai.com`, 그 외(mock) 기본값 반환(현재 anthropic 기본 URL 의존부 제거). GMS 사용 시 `app.ai.base-url`(`APP_AI_BASE_URL`) 로 게이트웨이 주소 주입하므로 기본값은 fallback 일 뿐.
  - `resolvedModel()`: anthropic 기본 `claude-...` 분기 제거. openai 기본 `gpt-4.1` 유지(실제는 `APP_AI_MODEL=gpt-4o` 등 주입). mock 기본값은 무해한 placeholder.
- `application.yaml` 의 `app.ai.api-key` 폴백 체인에서 `ANTHROPIC_API_KEY` 제거:
  - 현재: `api-key: ${AI_API_KEY:${OPENAI_API_KEY:${ANTHROPIC_API_KEY:}}}`
  - 변경: `api-key: ${AI_API_KEY:${OPENAI_API_KEY:}}`
- **컴파일/참조 정합**: 프로젝트 전역에서 `AnthropicClaudeClient`·`isAnthropic`·`validateAnthropicKey` 참조를 grep 해 모두 제거/대체(테스트·config 포함). 누락 시 빌드 실패.
**비즈니스 규칙**: 없음(인프라 정리).
**완료 기준**:
- [ ] `AnthropicClaudeClient` 삭제 후 `./gradlew build` 통과.
- [ ] `provider=openai`(GMS 키·base-url·model 주입) 부팅·호출 정상.
- [ ] `provider` 미설정/`mock` 부팅 시 `MockClaudeClient` 단독 활성(빈 충돌 없음).
- [ ] anthropic 관련 잔재(클래스·메서드·yaml 키·환경변수 폴백) 없음.

---

### T02: 입력 커맨드 구조화 — `SuggestionRequest` 확장
**레이어**: `ai/client/dto`
**파일**: `src/main/java/com/ssafy/nanum/ai/client/dto/SuggestionRequest.java`
**구현 내용**:
- 기존 record `SuggestionRequest(List<ImagePart> images, String keywords)` 에 **구조화 필드 컨테이너**를 추가한다.
  - 권장: 중첩 record `Details` 신설.
    ```java
    public record SuggestionRequest(
        List<ImagePart> images,
        String keywords,            // 하위호환(추가 메모)
        Details details
    ) {
        public record ImagePart(String mediaType, String base64) {}
        public record Details(
            String itemName,        // 상품명/품목 (식별 1순위 앵커)
            String usedPeriod,
            String condition,
            String defects,
            String accessories,
            String purchasePrice,
            String tradeMethod
        ) {}
    }
    ```
- 모든 필드 nullable 허용. 빈 문자열/`null` 은 "값 없음" 으로 취급.
**완료 기준**:
- [ ] `images` 필수 외 나머지 전부 optional.
- [ ] 기존 `keywords` 필드 제거하지 않음(하위호환).
- [ ] `OpenAiCodexClient`·`MockClaudeClient` 가 새 시그니처로 컴파일됨.

---

### T03: 서비스 — `AiSuggestionService` 시그니처/매핑 변경
**레이어**: `ai/service`
**파일**: `src/main/java/com/ssafy/nanum/ai/service/AiSuggestionService.java`
**구현 내용**:
- 메서드 시그니처를 구조화 입력을 받도록 확장:
  ```java
  public AiPostSuggestionResponse suggest(
      Long memberId,
      List<MultipartFile> images,
      String keywords,
      String itemName, String usedPeriod, String condition, String defects,
      String accessories, String purchasePrice, String tradeMethod) { ... }
  ```
  (또는 컨트롤러에서 `SuggestionRequest.Details` 로 묶어 넘겨도 무방 — 단 서비스가 검증·base64 인코딩·정규화 책임 보유.)
- 기존 `validate(...)` (이미지 1~5장 / MIME / 5MB / keywords 길이)는 **그대로 유지**. 신규 구조화 필드는 길이만 가볍게 트림(서버 측 max는 §2 표 기준, 초과 시 잘라서 보내거나 `VALIDATION_FAILED` — 프론트가 maxlength 거므로 자르기 권장).
- `SuggestionRequest` 구성 시 7개 필드를 `Details` 로 채워 전달. 빈/`null` 은 정규화(공백 트림 → 빈 문자열).
- `sanitize(...)` (가격 양수·start<buyNow·tags 5개 제한·기본값) **유지하되, 가격 보정 로직을 전용 메서드 `normalizePrices(...)` 로 분리·강화**(§5b 가격 추천 참조):
  - **100원 단위 반올림**(경매 입찰 100원 단위 규칙 정합). 금액 ≥ 100,000 이면 1,000원 단위로 추가 반올림(보기 좋게).
  - `시작가 < 즉시구매가` 불변식 보장 + **최소 갭**(예: 즉시구매가 ≥ 시작가 × 1.2, 위반 시 즉시구매가 상향 또는 즉시구매가 null 처리).
  - 음수·0·비정상은 null. `tradeType=DONATION` 이면 두 가격 모두 null.
  - > **확장 포인트**: 가격 산출 방식을 나중에 (B) 하이브리드(LLM=시세 V만 반환 → 백엔드가 시작가/즉시구매가 계산)로 바꿀 때, **이 `normalizePrices` 메서드만 교체**하면 되도록 가격 로직을 여기 한 곳에 모은다. 컨트롤러·응답 DTO·프론트는 불변.
**비즈니스 규칙**: 검증은 LLM 호출 *전* (불필요 토큰 비용 차단). 가격 보정은 LLM 응답 *후* 단일 메서드에서.
**완료 기준**:
- [ ] 7개 구조화 필드가 모두 비어도(이미지만) 200 동작.
- [ ] 검증 실패가 LLM 호출 전 차단됨.
- [ ] 가격 보정이 `normalizePrices` 한 메서드에 모임(100원 반올림·갭·null 처리).
- [ ] 응답 DTO에 키·프롬프트 원문 없음.

---

### T04: 컨트롤러 — `AiPostController` multipart part 추가
**레이어**: `ai/controller`
**파일**: `src/main/java/com/ssafy/nanum/ai/controller/AiPostController.java`
**구현 내용**:
- `@RequestPart(required=false)` 로 7개 구조화 part + 기존 `keywords` 수신:
  ```java
  @PostMapping(value = "/ai-suggestions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AiPostSuggestionResponse> suggest(
      @AuthMember Long memberId,
      @RequestPart("images") List<MultipartFile> images,
      @RequestPart(value = "keywords", required = false) String keywords,
      @RequestPart(value = "itemName", required = false) String itemName,
      @RequestPart(value = "usedPeriod", required = false) String usedPeriod,
      @RequestPart(value = "condition", required = false) String condition,
      @RequestPart(value = "defects", required = false) String defects,
      @RequestPart(value = "accessories", required = false) String accessories,
      @RequestPart(value = "purchasePrice", required = false) String purchasePrice,
      @RequestPart(value = "tradeMethod", required = false) String tradeMethod) {
      return ResponseEntity.ok(aiSuggestionService.suggest(
          memberId, images, keywords, itemName, usedPeriod, condition, defects, accessories, purchasePrice, tradeMethod));
  }
  ```
- try/catch 금지(GlobalExceptionHandler).
> 참고: 텍스트 part 가 `text/plain` 으로 안 오고 form-field 로 와도 `@RequestPart String` 으로 바인딩됨. 프론트는 `FormData.append` 로 문자열 전송(§T09).
**완료 기준**:
- [ ] 7개 part 누락 시에도 정상(전부 optional).
- [ ] 비로그인 호출 → 401.

---

### T05: 프롬프트 강화 — `OpenAiCodexClient` (시스템 프롬프트 + user content 구조화) ★핵심
**레이어**: `ai/client`
**파일**: `src/main/java/com/ssafy/nanum/ai/client/OpenAiCodexClient.java`
**전제 — 손대지 않는 것**: `/v1/responses` 엔드포인트·`toRequestBody`의 `text.format=json_schema`(`jsonSchemaFormat()`)·`input_image` 블록·`parseResponse()`·에러 처리(`AI_SUGGESTION_FAILED`)·로그 정책. GMS 에서 현재 정상 동작 중이므로 **호출 구조는 불변**, 아래 2곳 텍스트만 변경.
**구현 내용**:
- (1) `userContent(...)` — 현재 `"키워드: {keywords}"` 한 줄 + 이미지. 이를 **구조화 필드 기반 `input_text`** 로 교체. **값이 있는 항목만** 라벨과 함께 직렬화(시스템 프롬프트엔 끼워넣지 말 것 — 인젝션 표면 축소):
  ```
  [상품 정보]
  · 상품명/품목: {itemName}
  · 사용 기간/구매 시기: {usedPeriod}
  · 상태 등급: {condition}
  · 하자 여부: {defects}
  · 구성품: {accessories}
  · 구매한 가격: {purchasePrice}
  · 거래 방식/지역: {tradeMethod}
  · 추가 메모: {keywords}
  (빈 항목은 줄 자체를 생략)

  첨부한 사진과 위 정보를 분석해서 등록 정보를 JSON 형식(listing_suggestion)에 맞춰 작성해줘.
  ```
  - 모든 항목이 비면 "첨부한 사진을 분석해서 ... JSON 형식에 맞춰 작성해줘." 한 줄만.
- (2) `systemPrompt()` — 교체. description 출력 형식을 §5 포맷으로 고정. 핵심 지침:
  - description 첫 줄: 라벨 없는 자연스러운 한 문장 요약.
  - 이어서 이모지 섹션 `📦 상태 정보` / `🎁 구성품` / `💰 구매가` / `🤝 거래 방식`, 각 항목 `· 라벨 : 값`.
  - 마지막: 판매사유 한 줄(있을 때만).
  - **입력에 값 없는 항목/섹션은 통째로 생략**(빈 라벨 출력 금지).
  - **없는 정보 지어내기 금지** — 특히 하자는 입력에 없으면 "없음"으로 단정하지 말고 언급 안 함.
  - 가격: 사용자가 입력한 **"구매한 가격"만** `💰 구매가` 에 표기. **"정가"·"판매가"·"희망가" 문구 금지**. 금액 천단위 콤마.
  - description 은 줄바꿈(`\n`) 포함 plain text. 마크다운 헤더(`#`)·코드블록 쓰지 말 것.
  - 제목/카테고리/trade_type/가격/tags 규칙은 AI-1 그대로 유지.
- **가격 힌트 활용**: `purchasePrice` 가 있으면 `suggested_start_price`/`suggested_buy_now_price` 추정 정확도 향상의 **내부 힌트**로 활용하도록 시스템 프롬프트에 1줄 안내. 단 **description 본문엔 판매가/희망가 문구 금지**(구매가만).
> ⚠️ `description` 줄바꿈/이모지가 `json_schema` strict 의 string 필드 안에 그대로 담겨야 한다. 스키마(`jsonSchemaFormat()`)의 `description` 필드 설명 문구를 "2~4문장" → "요약 1문장 + 이모지 섹션 형식의 여러 줄 텍스트(줄바꿈 포함)" 로 갱신하면 모델 준수도가 올라간다(스키마 구조 자체는 불변, 필드 description 문자열만 보정).
**완료 기준**:
- [ ] 빈 항목은 user content·description 양쪽에서 생략됨(빈 라벨 미출력).
- [ ] description 에 "정가/판매가/희망가" 문구 미출현.
- [ ] description 이 §5 예시 형태(요약 + 이모지 섹션)로 생성됨(GMS=openai 로 수동 1회 확인).
- [ ] 키/프롬프트 원문이 로그·응답에 없음.

#### 시스템 프롬프트(instructions) 초안 (Codex 참고)
```
너는 한국 중고거래 플랫폼 '나눔터'의 상품 등록 도우미다.
사용자가 올린 상품 사진과 [상품 정보]를 보고, 실제 사진에 근거한 정확하고 매력적인 등록 정보를 작성한다.

[식별] '상품명/품목'이 주어지면 그것을 1순위 단서로 삼아 제목·카테고리·trade_type을 정한다(사용자가 명시한 품목을 사진보다 우선 신뢰). 비어 있으면 사진으로 식별한다.
[제목] 80자 이내, 핵심 모델명/상태/구성 포함. 사진에서 확인 불가한 세부는 단정하지 않는다. 과장·허위 금지.
[category] 전자기기/의류/가구/도서/유아동/스포츠/기타 중 가장 적합한 하나.
[trade_type] 유상거래가 자연스러우면 AUCTION, 무상나눔이 어울리면 DONATION.
[가격(원) — 경매(AUCTION)일 때만, 나눔이면 둘 다 null]
  1) 공정 시세(V)를 추정한다. '구매한 가격'이 있으면 그것을 앵커로 상태·사용기간·하자로 감가한다:
     - 새상품급(S) 80~90% / 사용감 적음(A) 60~75% / 사용감 보통(B) 45~60% / 사용감 많음(C) 30~45% (구매가 대비)
     - 하자가 있으면 추가 차감, 인기·품귀 모델이면 소폭 상향.
     - 구매가가 없으면 사진과 카테고리로 한국 중고시세를 직접 추정한다(확신 낮으면 보수적으로).
  2) suggested_buy_now_price ≈ V (시세 상한, V의 1.0~1.1배).
     suggested_start_price ≈ V 의 약 60%(0.5~0.7배) — 입찰을 유도하기 위해 낮게 잡는다.
  3) start_price < buy_now_price 를 항상 지킨다. 추정이 어려우면 해당 값 null.
  4) '구매한 가격'은 가격 추정의 내부 참고로만 쓴다. 설명 본문(description)에는 판매가/희망가로 절대 쓰지 않는다.
  ※ 100원 단위 반올림·최소 갭 등 최종 보정은 서버가 하므로, 너는 대략적인 추천값만 제시하면 된다.
[tags] 검색 키워드 2~5개.

[description 작성 형식 — 반드시 이 구조를 따른다]
1) 첫 줄: 라벨 없는 자연스러운 한 문장 요약.
2) 빈 줄 후, 값이 있는 섹션만 순서대로 출력한다(없으면 섹션 통째 생략):
   📦 상태 정보   → · 사용 기간 : ...  · 상태 등급 : ...  · 하자 여부 : ...
   🎁 구성품      → · 포함/분실 품목을 자연스럽게
   💰 구매가      → · {구매한 가격}원에 구매   (단위 원, 천단위 콤마)
   🤝 거래 방식   → · 거래 방식/지역
3) 마지막: 판매 사유 한 줄(정보에 있을 때만).

[금지/주의]
- 입력에 없는 정보를 지어내지 않는다. 특히 하자는 입력에 없으면 '없음'이라 단정하지 말고 언급하지 않는다.
- 빈 라벨(값 없는 '· 라벨 :')을 출력하지 않는다.
- '정가', '판매가', '희망가'라는 단어를 description에 쓰지 않는다. 가격은 '구매한 가격'만 💰 구매가에 표기한다.
- 마크다운 헤더(#)나 코드블록을 쓰지 않는다. 일반 텍스트와 줄바꿈만 사용한다.

결과는 listing_suggestion JSON 스키마에 맞춰 제출한다.
```
> ⚠️ 구조화 값([상품 정보])은 **user content(`input_text`)** 로만 전달. 시스템 프롬프트(instructions)에 직접 끼워넣지 말 것(프롬프트 인젝션 표면 축소 — AI-1 §4 경고 계승).

---

### T06: Mock 폴백 — `MockClaudeClient` 포맷 정합화
**레이어**: `ai/client`
**파일**: `src/main/java/com/ssafy/nanum/ai/client/MockClaudeClient.java`
**구현 내용**:
- 더미 `description` 을 §5 이모지 포맷의 **간략 예시**로 바꿔, 프론트 미리보기/줄바꿈 렌더가 데모(키 없이)에서도 확인되게 한다(`generated=false` 유지).
  - 예: 첫 줄 요약 + `📦 상태 정보`/`🤝 거래 방식` 2섹션 정도(들어온 `details` 값이 있으면 반영, 없으면 안내 문구).
- 새 `SuggestionRequest.Details` 시그니처로 컴파일 정합(빈 details 안전 처리).
- 나머지(category="기타", tradeType="AUCTION", 가격 null, tags) AI-1 그대로.
**완료 기준**:
- [ ] 키 없이도 200 + `generated=false`.
- [ ] Mock description 에도 줄바꿈/이모지 섹션이 포함돼 프론트 렌더 검증 가능.

---

## 4. 태스크 목록 (프론트엔드)

### T07: 진입 가드 — 글쓰기 화면 "AI로 자동작성" 버튼
**레이어**: `frontend/app/src/views`
**파일**: `frontend/app/src/views/WriteAuctionView.vue`, `frontend/app/src/views/WriteDonationView.vue`
**구현 내용**:
- 현재 두 화면은 `ai-helper` 섹션에서 **인라인** 으로 `suggestWithAi()` 를 호출해 폼을 직접 prefill 한다. 이를 **전용 페이지 진입 방식으로 교체**:
  - "AI로 자동작성" 버튼은 `uploader.items.value.length > 0` (사진 1장 이상)일 때만 활성. 0장이면 `disabled` + 안내 문구("사진을 1장 이상 등록하면 AI 자동작성을 쓸 수 있어요.").
  - 클릭 시 인라인 호출 대신 **AI 자동작성 전용 페이지(T08)로 라우팅**. 이때 현재 첨부 이미지(`uploader.files.value`)와 거래유형(auction/donation)을 전용 페이지로 전달해야 한다.
- **이미지 전달 방식** [설계 결정 — §6.1, (A) Pinia store 확정]: 라우터 params 로 File 객체 전달 불가하므로, **경량 Pinia 스토어 `stores/aiDraft.ts`(`useAiDraftStore`)** 에 첨부 File[] + tradeType + 입력값/결과를 임시 보관. 전용 페이지 복귀 시 글쓰기 폼이 같은 이미지·결과를 store 에서 받는다.
- 기존 인라인 `aiKeywords`/`suggestWithAi`/`canSuggest`/`aiNotice` 관련 코드는 제거 또는 전용 페이지로 이동.
**완료 기준**:
- [ ] 사진 0장이면 버튼 비활성 + 안내 노출, 페이지 진입 차단.
- [ ] 사진 1장 이상이면 전용 페이지로 진입(이미지 동반).
- [ ] auction/donation 각각에서 동작.

---

### T08: AI 자동작성 전용 페이지 신설 (View + 라우트 + draft store)
**레이어**: `frontend/app/src/views` + `frontend/app/src/router/index.ts` + `frontend/app/src/stores`
**파일**:
- 신규 `frontend/app/src/views/AiSuggestView.vue`
- 신규 `frontend/app/src/stores/aiDraft.ts` (`useAiDraftStore`)
- 라우트 추가 `frontend/app/src/router/index.ts`
**구현 내용**:
- `useAiDraftStore`: `images: File[]`, `tradeType: 'auction'|'donation'`, 입력 7필드, AI 결과(`AiPostSuggestion` + 사용자가 수정한 최종값) 임시 보관. 글쓰기 ↔ AI 페이지 간 전달 매개체.
- 라우트(둘 다 `requiresAuth: true`):
  - `{ path: '/posts/new/auction/ai', name: 'post-write-auction-ai', component: () => import('@/views/AiSuggestView.vue'), meta: { requiresAuth: true } }`
  - `{ path: '/posts/new/donation/ai', name: 'post-write-donation-ai', component: () => import('@/views/AiSuggestView.vue'), meta: { requiresAuth: true } }`
  - (tradeType 은 라우트 name 또는 store 로 구분.)
  - 가드: store 에 이미지가 없으면(직접 URL 진입 등) 글쓰기 화면으로 되돌림.
- 페이지 구성:
  1. **구조화 입력 폼**(전부 optional, 빈칸 허용) — §2 표의 7개 필드. **`itemName` 을 맨 위 첫 필드로 배치하고 "권장" 표시**:
     - `itemName` (text, **맨 위·권장**, placeholder 예 "노트북, 아이패드, 애플펜슬")
     - `usedPeriod` (text)
     - `condition` (select: `새상품급(S급)`/`사용감 적음(A급)`/`사용감 보통(B급)`/`사용감 많음(C급)`/미선택)
     - `defects` (textarea)
     - `accessories` (text/textarea)
     - `purchasePrice` (text, inputmode numeric, **라벨 "구매한 가격"** — "정가" 단어 금지)
     - `tradeMethod` (text)
     - (선택) 추가 메모 = 기존 `keywords`
  2. **[작성]** 버튼 → `useAiSuggestion.requestSuggestion(...)` 호출(T09 확장 시그니처). 로딩 표시(`isSuggesting`).
  3. **미리보기 + 수정 영역**: 응답의 `title`/`description`(textarea, 줄바꿈 유지)/`category`/`tradeType`/`suggestedStartPrice`/`suggestedBuyNowPrice` 를 **편집 가능 필드**로 노출. 사용자가 바로 고칠 수 있다.
  4. `generated === false` 면 "데모 추정" 라벨 표시.
  5. **[이 내용으로 작성]** 버튼 → 편집된 값 + 첨부 이미지를 store 에 담고 글쓰기 폼으로 복귀(글쓰기 View 가 store 에서 prefill).
- Wise DS 토큰만 사용(새 색상 토큰 발명 금지). 기존 `field`/`form-section`/`ai-helper` 스타일 클래스 재사용.
**완료 기준**:
- [ ] 7개 필드 전부 비워도 [작성] 가능(이미지만으로 호출).
- [ ] 응답값이 편집 가능한 폼으로 표시되고 사용자가 수정 가능.
- [ ] description textarea 에 줄바꿈이 보존됨.
- [ ] "데모 추정" 라벨이 `generated=false` 일 때만 노출.
- [ ] [이 내용으로 작성] → 글쓰기 폼에 prefill + 이미지 유지된 채 복귀.

---

### T09: composable 확장 — `useAiSuggestion`
**레이어**: `frontend/app/src/composables`, `frontend/app/src/types`
**파일**: `frontend/app/src/composables/useAiSuggestion.ts`, `frontend/app/src/types/aiSuggestion.ts`
**구현 내용**:
- `requestSuggestion` 시그니처를 구조화 입력 객체를 받도록 확장(하위호환 위해 옵셔널 객체 권장):
  ```ts
  export interface AiSuggestionInput {
    itemName?: string
    usedPeriod?: string
    condition?: string
    defects?: string
    accessories?: string
    purchasePrice?: string
    tradeMethod?: string
    keywords?: string
  }
  function requestSuggestion(images: File[], input: AiSuggestionInput): Promise<AiPostSuggestion>
  ```
- `FormData` 에 이미지(최대 5장) + **값이 있는 필드만** append(빈 문자열은 보내지 않음 → 백엔드 "값 없음" 정합).
- 응답 타입 `AiPostSuggestion` 은 **변경 없음**(description 만 포맷 변경된 plain text).
- 공통 `useApi`/`request` 경유(토큰 수동 부착 금지) — 기존 그대로.
**완료 기준**:
- [ ] 빈 필드는 FormData 에서 제외.
- [ ] 토큰 수동 부착 없이 공통 apiClient 경유.

---

### T10: 게시글 상세 화면 줄바꿈 렌더
**레이어**: `frontend/app/src/views`
**파일**: `frontend/app/src/views/PostDetailView.vue`
**구현 내용**:
- `post.content` 는 `<p class="detail-description">{{ post.content }}</p>` (line 230)로 렌더되며 현재 `.detail-description` 에 `white-space` 가 없어 **줄바꿈이 사라진다**.
- `.detail-description` 스타일(없으면 신규)에 `white-space: pre-line;` 추가(연속 공백은 접되 `\n` 줄바꿈은 보존). 필요 시 `word-break: break-word;` 도.
- AuctionDetailView 는 설명을 직접 렌더하지 않고 PostDetailView 로 링크하므로(`게시글 보기 ›`) **PostDetailView 한 곳만** 수정하면 경매/나눔 모두 커버.
**완료 기준**:
- [ ] 이모지 섹션 줄바꿈이 상세 화면에서 그대로 보임.
- [ ] 기존 단문 설명도 깨지지 않음.

---

## 5. description 출력 포맷 (확정)

description 은 **줄바꿈 포함 plain text** 로 생성·저장된다.

구조:
1. 첫 줄: 라벨 없는 자연스러운 한 문장 요약.
2. 빈 줄 후, **값이 있는 섹션만**:
   - `📦 상태 정보` — `· 사용 기간 : …` / `· 상태 등급 : …` / `· 하자 여부 : …`
   - `🎁 구성품` — `· 포함/분실 품목`
   - `💰 구매가` — `· {구매한 가격}원에 구매` (천단위 콤마)
   - `🤝 거래 방식` — `· 거래 방식/지역`
3. 마지막: 판매 사유 한 줄(있을 때만).

규칙:
- **빈 항목/섹션 통째 생략**(빈 라벨 출력 금지).
- **없는 정보 지어내기 금지**(특히 하자 "없음" 단정 금지 — 언급 안 함).
- 가격은 **"구매한 가격"만** `💰 구매가` 에. **"정가/판매가/희망가" 금지**.

참고 출력 예시:
```
에어팟 프로 2세대, 3개월 사용한 풀구성 제품 깔끔하게 정리합니다.

📦 상태 정보
· 사용 기간 : 3개월
· 상태 등급 : 사용감 적음 (A급)
· 하자 여부 : 우측 하단 미세 기스, 기능 이상 없음

🎁 구성품
· 박스 · 정품 충전기 포함
· 설명서 분실

💰 구매가
· 329,000원에 구매

🤝 거래 방식
· ○○역 인근 직거래 / 반값택배 가능

선물받았는데 사용하지 않아 내놓습니다.
```

---

## 5b. 가격 추천 로직 (시작가 / 즉시구매가) — 방식 (C)

> 경매(AUCTION)일 때만. 나눔이면 두 값 모두 null. 응답 필드(`suggestedStartPrice`/`suggestedBuyNowPrice`)·`json_schema` 구조 **변경 없음** — LLM이 두 값을 직접 채우고 백엔드가 보정한다.

**역할**
- **즉시구매가** = 시세 상한("지금 사면 이 값"). 합리적 시세 ~ 약간 프리미엄.
- **시작가** = 입찰 유도용 미끼. 낮게 잡아 참여·경쟁 유발.
- 관계: `시작가 < 시세 ≈ 즉시구매가`.

**LLM 휴리스틱**(프롬프트, T05 instructions에 포함):
1. 공정 시세 V 추정 — **구매가 앵커 + 상태/사용기간/하자 감가표**(S 80~90% / A 60~75% / B 45~60% / C 30~45%). 구매가 없으면 사진·카테고리로 직접 추정.
2. 즉시구매가 ≈ V(×1.0~1.1), 시작가 ≈ V×0.6(0.5~0.7).

**백엔드 보정**(T03 `normalizePrices`, LLM 응답 후):
- **100원 단위 반올림**(입찰 100원 단위 규칙), ≥100,000원은 1,000원 단위.
- `시작가 < 즉시구매가` 불변식 + 최소 갭(즉시구매가 ≥ 시작가×1.2) 강제.
- 비정상(음수·0)·나눔 → null.

**확장 경로 (후속 디벨롭)**: 방식 (B) 하이브리드(LLM=시세 V만, 가격은 백엔드 공식)로 전환 시 → `json_schema`에 `estimated_market_value` 추가 + `normalizePrices` 교체. **응답 DTO·컨트롤러·프론트 불변** → 국소 변경으로 마이그레이션 가능. (이번 스프린트는 (C)로 진행, LLM 정교화는 후속)

---

## 6. [설계 결정 — 확정됨]

1. **전용 페이지 ↔ 글쓰기 폼 간 이미지/상태 전달 매개체**: **(A) 경량 Pinia store `useAiDraftStore`** 로 확정(File[] + tradeType + 입력값 + AI 결과 임시 보관). 라우터로 File 전달 불가 문제를 해결, 새로고침 시 초기화되나 임시 초안이므로 허용.
2. **provider 단일화**: 운영 = `openai`(GMS, gpt-4o, `OpenAiCodexClient`). **anthropic 경로 삭제**(T01). mock 은 폴백 유지. → 프롬프트 포맷(§5)은 **`OpenAiCodexClient` 와 `MockClaudeClient` 양쪽에 반영**(둘이 남는 전부).

3. **가격 추천 방식**: **(C) 확정** — LLM이 시작가/즉시구매가 직접 반환 + 프롬프트에 휴리스틱(구매가 앵커→감가→시작가≈시세60%) + 백엔드 `normalizePrices` 보정(§5b). (B) 하이브리드는 후속 디벨롭(구조상 국소 전환 가능). `priceRationale`(추천 근거 1줄) 필드는 이번엔 **미포함**(스키마 동결 유지).

> 위 1·2·3 및 나머지(진입 가드·7개 필드·포맷·줄바꿈·미리보기/수정/복귀·stateless·라이브러리 금지)는 **모두 확정** — 추가 결정 불필요.

---

## 7. 주의사항 (함정 포인트 — CLAUDE.md §14 계승)

| 함정 | 처리 |
|---|---|
| 신규 라이브러리 도입 | SDK 금지. 기존 `RestClient` 직접 호출 유지(`OpenAiCodexClient` 의 `/v1/responses`) |
| 호출 구조 재작성 | `OpenAiCodexClient` 의 엔드포인트·`json_schema`·`input_image` 는 GMS 에서 동작 중 → 불변. 프롬프트·user content 텍스트만 변경 |
| anthropic 잔재 | `AnthropicClaudeClient`·`AiProperties` 분기·`application.yaml` `ANTHROPIC_API_KEY` 폴백·테스트 참조까지 전부 제거(빌드 깨짐 방지) |
| mock 삭제 금지 | 기본 `provider: mock` → mock 빈 없으면 키 없는 부팅/CI 실패. 안전망 유지 |
| API 키/프롬프트 노출 | 환경변수만. 응답 DTO·로그·예외 메시지에 키/프롬프트 원문 금지(기존 로그 정책 유지) |
| 프롬프트 인젝션 | 구조화 7필드는 **user content(`input_text`)** 로만. instructions 에 끼워넣지 말 것 |
| 가격 문구 오염 | description 본문에 "정가/판매가/희망가" 금지. 구매가만 표기. 실제 판매금액은 시작가/즉시구매가 입력란 |
| 환각 | 입력에 없는 항목·하자 "없음" 단정 금지. 빈 섹션 생략 |
| DB 변경 유혹 | stateless 유지. Flyway·테이블·post 스키마 변경 금지. `PostService.create`·`POST /api/posts` 계약 불변 |
| 줄바꿈 소실 | description 은 줄바꿈 plain text → 상세화면 `white-space: pre-line` 없으면 한 줄로 뭉개짐 (T10) |
| File 라우팅 | router params 로 File 전달 불가 → Pinia `useAiDraftStore` (§6.1) |
| 빈 part 처리 | 프론트는 빈 필드 미전송, 백엔드 part 전부 `required=false` |

---

## 8. 검증 (Codex 완료 기준)
- [ ] `AnthropicClaudeClient` 삭제 후 `./gradlew build` 통과(anthropic 참조 잔재 0).
- [ ] `provider=mock`(키 없음) 부팅 성공 + 구조화 part 포함/미포함 모두 `POST /api/posts/ai-suggestions` 200(`generated=false`).
- [ ] `provider=openai` + GMS(base-url·key·model=gpt-4o) 주입: 구조화 7필드 일부만 채워 호출 → description 이 §5 포맷(요약 + 값 있는 이모지 섹션만), "정가/판매가/희망가" 미출현, 빈 섹션 생략(수동 1회 확인).
- [ ] 경매(AUCTION) 추천 시 시작가 < 즉시구매가, 둘 다 100원 단위, 구매가 입력 시 감가 반영(수동 1회 확인). 나눔(DONATION) 추천 시 두 가격 null.
- [ ] 이미지 0장 → 400 `AI_IMAGE_REQUIRED` / 6장 → `AI_IMAGE_TOO_MANY` / 비이미지·5MB 초과 → 각 400.
- [ ] 비로그인 → 401.
- [ ] 응답·로그에 API 키·프롬프트 원문 없음.
- [ ] 프론트: 사진 0장 → 버튼 비활성; 1장 이상 → 전용 페이지 진입 → 7필드 입력(빈칸 허용) → [작성] → 미리보기/수정 → [이 내용으로 작성] → 글쓰기 폼 prefill(이미지 유지) → 기존 `POST /api/posts` 등록까지 한 흐름 동작.
- [ ] 상세화면에서 description 줄바꿈/이모지 섹션이 보임(`white-space: pre-line`).

> 리뷰는 별도 패스(`nanum-review`). 머지 후 `docs/code-graph.md` `ai` 도메인 앵커(provider 단일화·요청 계약·신규 라우트/View/store) 갱신, 체크리스트 짝 파일 동기화.
