# Sprint AI-1 구현 스펙 — AI 상품 등록 도우미 (사진+키워드 → 제목/설명/카테고리/추천가 자동 생성)

> 작성: 2026-06-23 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 백엔드 신규 `ai` 도메인 + 프론트 게시글 등록 화면 연동
> 설계 근거: `docs/code-graph.md`(post 앵커), `payment/pg/*`(외부 클라이언트 추상화 패턴 재사용), CLAUDE.md §3·§10·§11
> 한 줄 요약: **사진 1~5장 + 키워드** 를 올리면 Claude API(Vision)가 **제목·설명·카테고리·거래유형·추천 시작가·추천 즉시구매가** 를 돌려주고, 프론트는 게시글 등록 폼을 자동으로 채운다. **DB에 저장하지 않는 stateless 추천 API.**

---

## 0. 범위 — 반드시 지킬 것

### ✅ 이 스펙에서 구현
- 신규 `ai` 도메인(**단순 도메인, 계층형** — `controller / service / dto` + 외부 클라이언트 `ai/client`).
- 외부 LLM 클라이언트 추상화: `ClaudeClient` 인터페이스 + `AnthropicClaudeClient`(실제 호출) + `MockClaudeClient`(키 없을 때 폴백). **`PgClient`/`TossPgClient`/`MockPgClient` 패턴을 그대로 미러링** (`@ConditionalOnProperty`).
- 추천 엔드포인트 1개: `POST /api/posts/ai-suggestions` (multipart: 이미지 + 키워드). **제목·설명·카테고리·거래유형·추천가만** 반환(점수/랭킹류 없음).
- `app.ai.*` 설정 프로퍼티 + 환경변수 주입(`ANTHROPIC_API_KEY`).
- 프론트: 게시글 등록 화면에 "AI로 자동 작성" 버튼 → 추천값으로 폼 prefill.

### ❌ 이 스펙에서 하지 말 것
- **추천 결과를 DB에 저장하지 말 것** — 순수 조회/생성 보조. 새 테이블·Flyway 마이그레이션 없음.
- **게시글 생성 로직(`PostService.create`) 수정 금지** — 추천은 등록 *이전* 단계. 기존 `POST /api/posts` 계약 그대로.
- **Anthropic 공식 SDK 의존성 추가 금지** — 기존 `TossPgClient` 처럼 Spring `RestClient` 로 `/v1/messages` 직접 호출(신규 라이브러리 도입 회피, CLAUDE.md §1 에스컬레이션 회피).
- 비동기/스트리밍/대화 히스토리 없음. 단발성 요청-응답.

### 공통 설계
- 인증: `@AuthMember Long memberId` 필수(로그인 사용자만). 화이트리스트 아님.
- 에러 포맷 `{code, message, field?}`, `BusinessException` + `ErrorCode`.
- 이미지 검증: 기존 게시글 업로드와 동일 정책 — **MIME 화이트리스트(image/jpeg, image/png, image/webp) + 장당 5MB + 최대 5장**. (CLAUDE.md §11)
- API 키는 **환경변수만**, 코드 하드코딩 금지, **응답 DTO·로그에 키/원문 프롬프트 노출 금지**.
- 모델: 기본 `claude-haiku-4-5-20251001`(Vision 지원·빠름·저렴 → 라이브 데모 적합). `app.ai.model` 로 교체 가능(`claude-sonnet-4-6` 등 품질 우선 시).

---

## 1. 목표

| 항목 | 내용 |
|---|---|
| 관련 기능 | 게시글 등록(F-post create) 보조 — 신규 부가기능, 기존 F## 없음 → `F-AI-01` 로 신규 명명 |
| 관련 규칙 | 신규. 기존 R##(나눔·경매·결제)과 충돌 없음(추천만, 상태전이/잔액이동 없음) |
| 기술 제약 | Spring `RestClient`(신규 라이브러리 금지), `@ConfigurationProperties`, `@ConditionalOnProperty` 폴백, Jackson |
| 도메인 분류 | **단순 도메인(계층형)** — DB 미접근, 외부 API 호출만 |

---

## 2. API 설계

| Method | Path | Auth | Request(multipart) | Response |
|--------|------|------|---------|---------|
| POST | `/api/posts/ai-suggestions` | Bearer | `images`: List\<MultipartFile\>(1~5), `keywords`: String(선택, max 200) | `AiPostSuggestionResponse` |

### 요청
- `Content-Type: multipart/form-data`
- `images` (필수, 1장 이상 5장 이하): 상품 사진.
- `keywords` (선택, `@Size(max=200)`): 사용자가 추가로 주는 힌트(예: "에어팟 프로 2세대 거의 새것, 박스 있음").

### 응답 `AiPostSuggestionResponse` (record)
```json
{
  "title": "에어팟 프로 2세대 (박스 풀구성)",
  "description": "사용 기간 3개월, 생활기스 거의 없는 ...",
  "category": "전자기기",
  "tradeType": "AUCTION",                 // 사진/키워드로 나눔/경매 추천 (확정 아님, 사용자가 변경 가능)
  "suggestedStartPrice": 150000,          // tradeType=AUCTION 일 때만 값, 아니면 null
  "suggestedBuyNowPrice": 220000,         // null 가능
  "tags": ["애플", "이어폰", "무선이어폰"],
  "model": "claude-haiku-4-5-20251001",   // 어떤 모델이 생성했는지(디버그/투명성). 키는 절대 미포함
  "generated": true                       // false = Mock/폴백 응답 (키 미설정 등)
}
```
- `category` 값은 기존 게시글 카테고리 컨벤션을 따르도록 프롬프트로 유도(자유 텍스트, max 50자).
- `tradeType` 은 `Post.TradeType` enum 문자열(`DONATION`/`AUCTION`). 추천일 뿐 강제 아님 → 프론트에서 사용자가 변경 가능.

---

## 3. 태스크 목록

### T01: 설정 프로퍼티 — `AiProperties`
**레이어**: global config
**파일**: `src/main/java/com/ssafy/nanum/global/config/properties/AiProperties.java`
**구현 내용**:
- `@ConfigurationProperties(prefix = "app.ai")` record: `provider`, `apiKey`, `model`, `baseUrl`, `maxTokens`(Integer).
- `PgProperties` 미러링:
  - `normalizedProvider()` → 비었으면 `"mock"`.
  - `isAnthropic()` → `"anthropic".equals(normalizedProvider())`.
  - `resolvedBaseUrl()` → 비었으면 `"https://api.anthropic.com"`.
  - `resolvedModel()` → 비었으면 `"claude-haiku-4-5-20251001"`.
  - `resolvedMaxTokens()` → 비었으면 `1024`.
  - `validateAnthropicKey()` → `isAnthropic()` 인데 `apiKey` 없으면 `IllegalStateException("ANTHROPIC_API_KEY must be configured when app.ai.provider=anthropic")`.
- `@ConfigurationPropertiesScan` 또는 등록 위치는 기존 `PgProperties` 와 동일 방식 확인 후 맞출 것.

**application.yaml 추가** (`app.pg` 블록 옆):
```yaml
app:
  ai:
    provider: ${APP_AI_PROVIDER:mock}          # mock | anthropic
    api-key: ${ANTHROPIC_API_KEY:}
    model: ${APP_AI_MODEL:claude-haiku-4-5-20251001}
    base-url: ${APP_AI_BASE_URL:https://api.anthropic.com}
    max-tokens: ${APP_AI_MAX_TOKENS:1024}
```
**완료 기준**:
- [ ] 환경변수 없으면 `provider=mock` 으로 부팅 성공(데모/CI 환경에서 키 없이 동작).
- [ ] 키가 코드에 하드코딩되지 않음.

---

### T02: 외부 클라이언트 추상화 — `ClaudeClient`
**레이어**: `ai/client`
**파일**:
- `src/main/java/com/ssafy/nanum/ai/client/ClaudeClient.java` (인터페이스)
- `src/main/java/com/ssafy/nanum/ai/client/dto/SuggestionRequest.java` (입력 커맨드)
- `src/main/java/com/ssafy/nanum/ai/client/dto/SuggestionResult.java` (정규화된 출력)

**`ClaudeClient` 인터페이스**:
```java
public interface ClaudeClient {
    SuggestionResult suggest(SuggestionRequest request);
}
```
**`SuggestionRequest`** (record): `List<ImagePart> images`(각 `mediaType`(예 "image/jpeg") + `base64` 데이터), `String keywords`.
**`SuggestionResult`** (record): `title, description, category, tradeType, suggestedStartPrice(Long), suggestedBuyNowPrice(Long), List<String> tags, model, generated(boolean)`.

> 컨트롤러/서비스는 `MultipartFile` 을 받아 base64 로 인코딩해 `SuggestionRequest` 로 넘기고, 클라이언트는 LLM 호출 후 `SuggestionResult` 로 정규화해 반환. **서비스는 Anthropic API 스키마를 모른다.**

**완료 기준**:
- [ ] 인터페이스가 LLM 벤더 세부(메시지 포맷·헤더)를 전혀 노출하지 않음.

---

### T03: 실제 구현 — `AnthropicClaudeClient` (RestClient, Vision + Tool-use 구조화 출력)
**레이어**: `ai/client`
**파일**: `src/main/java/com/ssafy/nanum/ai/client/AnthropicClaudeClient.java`
**구현 내용** (`TossPgClient` 미러링):
- `@Component @ConditionalOnProperty(name = "app.ai.provider", havingValue = "anthropic")`.
- 생성자에서 `properties.validateAnthropicKey()` 호출 + `RestClient.builder().baseUrl(properties.resolvedBaseUrl()).build()`.
- **엔드포인트**: `POST /v1/messages`
- **헤더**:
  - `x-api-key: <apiKey>`
  - `anthropic-version: 2023-06-01`
  - `content-type: application/json`
- **요청 본문** (Anthropic Messages API):
  - `model`: `properties.resolvedModel()`
  - `max_tokens`: `properties.resolvedMaxTokens()`
  - `system`: 한국어 중고거래 카피라이팅 + 가격 추정 지침(아래 §4 시스템 프롬프트).
  - `messages`: 단일 user 메시지. content 블록 = 이미지 블록들 + 텍스트 블록(키워드).
    - 이미지 블록: `{"type":"image","source":{"type":"base64","media_type":"image/jpeg","data":"<base64>"}}`
    - 텍스트 블록: `{"type":"text","text":"키워드: <keywords>\n위 사진의 상품을 분석해서 도구로 등록 정보를 제출해줘."}`
  - **구조화 출력은 tool-use 강제**:
    - `tools`: 단일 도구 `submit_listing` 정의(`input_schema` = title/description/category/trade_type/suggested_start_price/suggested_buy_now_price/tags).
    - `tool_choice`: `{"type":"tool","name":"submit_listing"}` → 모델이 반드시 그 도구를 호출해 JSON 으로 답하게 강제(파싱 안정성 확보).
- **응답 파싱**: `content` 배열에서 `type=="tool_use"` 블록의 `input` 을 `SuggestionResult` 로 매핑. `model` 은 응답의 `model` 값, `generated=true`.
- **에러 처리** (`RestClientResponseException` / `RestClientException`):
  - 실패 시 로그(WARN, **프롬프트 원문·키 미포함**) 후 `BusinessException(ErrorCode.AI_SUGGESTION_FAILED)` throw. (서비스에서 폴백 전략 결정 — T04 참고)
- **금지**: 키·전체 요청바디를 `log` 에 남기지 말 것. 4xx 면 사용자 입력 문제일 수 있으니 메시지만, 5xx 면 일시 오류로 구분.

**완료 기준**:
- [ ] `tool_choice` 강제로 항상 구조화 JSON 수신.
- [ ] base64 이미지가 정상 첨부되어 Vision 분석됨.
- [ ] 키/프롬프트 원문이 로그·응답에 없음.

> ⚠️ **모델 ID 확인**: Vision 지원 최신 Claude는 `claude-opus-4-8` / `claude-sonnet-4-6` / `claude-haiku-4-5-20251001`. 데모 기본은 haiku(속도·비용), 품질 데모는 sonnet. Messages API 스펙은 구현 직전 `/claude-api` 스킬 또는 docs.anthropic.com 으로 헤더·바디 필드 최종 확인할 것.

---

### T04: Mock 폴백 — `MockClaudeClient`
**레이어**: `ai/client`
**파일**: `src/main/java/com/ssafy/nanum/ai/client/MockClaudeClient.java`
**구현 내용**:
- `@Component @ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock", matchHasher = ...)` — `havingValue="mock"` **및** `matchIfMissing = true`(키 미설정 기본값이 mock 이므로 누락 시에도 활성).
- LLM 호출 없이 결정적 더미 `SuggestionResult` 반환: keywords 를 title 에 일부 반영, `category="기타"`, `tradeType="AUCTION"`, `suggestedStartPrice=null`, `generated=false`.
**완료 기준**:
- [ ] 키 없이도 엔드포인트가 200 으로 동작(데모/테스트 안전망).
- [ ] `generated=false` 로 Mock 임을 프론트가 식별 가능.

> ⚠️ `AnthropicClaudeClient` 와 **빈 충돌 없게** — provider 값으로 정확히 하나만 활성되도록 `@ConditionalOnProperty` 조건을 검증할 것(`PgClient` 구성과 동일 전략).

---

### T05: 서비스 — `AiSuggestionService`
**레이어**: `ai/service`
**파일**: `src/main/java/com/ssafy/nanum/ai/service/AiSuggestionService.java`
**구현 내용**:
- `@Service`. (DB 미접근 → `@Transactional` 불필요. 외부 I/O 만.)
- 메서드 `AiPostSuggestionResponse suggest(Long memberId, List<MultipartFile> images, String keywords)`:
  1. 입력 검증: images 1~5장, 각 MIME 화이트리스트(image/jpeg·png·webp), 장당 5MB 이하, keywords 길이 ≤ 200. 위반 시 `BusinessException`(아래 ErrorCode).
  2. 각 이미지 → base64 인코딩 + mediaType 추출 → `SuggestionRequest` 구성.
  3. `claudeClient.suggest(request)` 호출.
  4. `SuggestionResult` → `AiPostSuggestionResponse` 매핑(가격 sanity: 음수면 null 처리, start < buyNow 아니면 buyNow null).
- **폴백 정책**: `AnthropicClaudeClient` 가 `AI_SUGGESTION_FAILED` 던지면 그대로 전파(프론트가 "AI 자동작성 실패, 직접 입력하세요" 처리). Mock 으로 강제 대체하지 않음(데모에서 거짓 성공 방지).
**완료 기준**:
- [ ] 검증 실패가 LLM 호출 전에 차단됨(불필요 토큰 소비·비용 방지).
- [ ] 응답 DTO에 키·내부 프롬프트 없음.

---

### T06: 컨트롤러 — `AiPostController`
**레이어**: `ai/controller`
**파일**: `src/main/java/com/ssafy/nanum/ai/controller/AiPostController.java`
**구현 내용**:
- `@RestController @RequestMapping("/api/posts")`.
- ```java
  @PostMapping(value = "/ai-suggestions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AiPostSuggestionResponse> suggest(
      @AuthMember Long memberId,
      @RequestPart("images") List<MultipartFile> images,
      @RequestPart(value = "keywords", required = false) String keywords) {
      return ResponseEntity.ok(aiSuggestionService.suggest(memberId, images, keywords));
  }
  ```
- try/catch 금지(GlobalExceptionHandler 처리).
**완료 기준**:
- [ ] 인증 없이는 401(`/api/posts/ai-suggestions` 는 화이트리스트 아님 — `SecurityConfig` 확인, 추가 설정 불필요해야 함).
- [ ] `GET /api/posts/{id}` 의 화이트리스트와 충돌 없는 별도 경로(`/ai-suggestions`).

---

### T07: ErrorCode 추가
**파일**: `src/main/java/com/ssafy/nanum/global/error/ErrorCode.java`
- [ ] `AI_SUGGESTION_FAILED` — "AI 추천 생성에 실패했습니다. 잠시 후 다시 시도하거나 직접 입력해 주세요." (502/503 계열 HTTP status 권장)
- [ ] `AI_IMAGE_REQUIRED` — "상품 사진을 1장 이상 첨부해 주세요." (400)
- [ ] `AI_IMAGE_TOO_MANY` — "사진은 최대 5장까지 분석할 수 있습니다." (400)
- [ ] `INVALID_IMAGE_TYPE` / 기존 업로드 검증 ErrorCode 가 이미 있으면 **재사용**(중복 추가 금지 — 게시글 업로드 검증 코드 먼저 확인).

---

### T08: 프론트 — 게시글 등록 화면 "AI 자동 작성"
**레이어**: `frontend/app/src`
**구현 내용**:
- 게시글 등록 View(글쓰기 화면, `views/` 내 등록 컴포넌트)에 **"AI로 자동 작성"** 버튼 추가.
- composable `composables/useAiSuggestion.ts`(fetch 래퍼):
  - `requestSuggestion(images: File[], keywords: string)` → `POST /api/posts/ai-suggestions` (multipart, `Authorization` 헤더는 공통 apiClient 경유).
  - 로딩 상태(`isSuggesting`) + 에러 처리.
- 버튼 클릭 → 이미 첨부한 이미지 + 키워드 입력값 전송 → 응답으로 **제목/설명/카테고리/거래유형/시작가/즉시구매가** 폼 필드 prefill.
- `generated=false`(Mock/폴백) 면 "데모 추정" 라벨 표시(선택).
- 사용자는 모든 prefill 값을 **수정 가능**(AI는 초안일 뿐).
**완료 기준**:
- [ ] 이미지 없이 버튼 누르면 안내 메시지.
- [ ] 응답 후 폼 자동 채움 + 사용자가 수정해 그대로 기존 `POST /api/posts` 로 등록 가능.
- [ ] 백엔드 auth 응답/토큰 구조(`{accessToken,...}`) 기준 공통 apiClient 재사용(직접 fetch에 토큰 수동 부착 금지).

---

## 4. 시스템 프롬프트 (T03 system 필드 — Codex 참고용 초안)

```
너는 한국 중고거래 플랫폼 '나눔터'의 상품 등록 도우미다.
사용자가 올린 상품 사진과 키워드를 보고, 매력적이고 정확한 등록 정보를 작성한다.

규칙:
- 제목: 80자 이내, 핵심 모델명/상태/구성 포함. 과장·허위 금지.
- 설명: 2~4문장. 상태, 구성품, 사용감, 거래 시 참고사항을 자연스러운 한국어로.
- category: 전자기기/의류/가구/도서/유아동/스포츠/기타 중 가장 적합한 하나(또는 유사 한국어 카테고리명).
- trade_type: 일반적으로 가치가 있어 유상거래가 자연스러우면 AUCTION, 무상나눔이 어울리면 DONATION.
- 가격(원): 한국 중고시세를 추정. start_price < buy_now_price. 모르면 null.
- tags: 검색 키워드 2~5개.
- 사진으로 식별 불가하면 추측을 최소화하고 keywords 를 우선한다.

반드시 submit_listing 도구를 호출해 결과를 제출한다.
```
> ⚠️ keywords 는 **user content** 로만 전달(시스템 프롬프트에 직접 끼워넣지 말 것 — 프롬프트 인젝션 표면 축소).

---

## 5. 주의사항 (함정 포인트)

| 함정 | 처리 |
|---|---|
| 신규 라이브러리 도입(에스컬레이션 기준) | Anthropic SDK 금지. 기존 Spring `RestClient` 로 `/v1/messages` 직접 호출(추가 의존성 0) |
| API 키 노출 | 환경변수 `ANTHROPIC_API_KEY` 만. 응답 DTO·로그·예외 메시지에 키/프롬프트 원문 금지 |
| 빈 충돌 | `@ConditionalOnProperty` 로 anthropic/mock 중 정확히 하나만 활성(`PgClient` 패턴). mock 은 `matchIfMissing=true` |
| 토큰 비용/지연 | 검증(이미지 수·크기·MIME)을 LLM 호출 *전* 에. 기본 모델 haiku(저렴·빠름) |
| 구조화 출력 깨짐 | `tool_choice` 강제 + `input_schema` 로 JSON 보장. 텍스트 파싱 의존 금지 |
| 프롬프트 인젝션 | keywords 는 user 메시지로만. 시스템 지침과 분리 |
| DB 변경 유혹 | 추천은 stateless. Flyway·테이블·post 스키마 변경 금지 |
| 데모 안정성 | 키 없거나 API 장애 시: 검증 실패는 명확한 에러, LLM 장애는 `AI_SUGGESTION_FAILED` 로 "직접 입력" 유도. Mock 으로 가짜 성공 위장 금지 |

---

## 6. 검증 (Codex 완료 기준)
- [ ] `./gradlew build` 통과.
- [ ] `provider=mock`(키 없음) 부팅 성공 + `POST /api/posts/ai-suggestions` 가 `generated=false` 더미 응답 200.
- [ ] `provider=anthropic` + 실제 키 설정 시, 샘플 상품 사진으로 호출 → 제목/설명/카테고리/가격 정상 수신(수동 1회 확인).
- [ ] 이미지 0장/6장/비이미지 파일/5MB 초과 → 각각 적절한 ErrorCode 400.
- [ ] 비로그인 호출 → 401.
- [ ] 응답·로그에 API 키·프롬프트 원문 없음.
- [ ] 프론트: 버튼 → 폼 prefill → 사용자가 수정 → 기존 `POST /api/posts` 등록까지 한 흐름 동작.

> 리뷰는 별도 패스(`nanum-review`). 머지 후 `docs/code-graph.md` 에 신규 `ai` 도메인 앵커(인덱스 + 섹션) 추가, 체크리스트 짝 파일 동기화.

---

## 7. [설계 결정 필요] — 구현 전 사용자/아키 확인 권장
1. **모델 기본값**: 데모 비용·속도 우선 `claude-haiku-4-5-20251001` vs 품질 우선 `claude-sonnet-4-6`. (데모면 haiku 권장, 발표 임팩트용 한두 케이스만 sonnet 테스트)
2. **레이트리밋**: 사용자당 호출 빈도 제한(비용 보호) 필요 여부 — MVP 미적용, 운영 시 고려.
