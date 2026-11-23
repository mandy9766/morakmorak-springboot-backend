# Sprint AI-6 스펙 — AI 추천 이미지 리사이즈/재인코딩 (GMS payload 한도 대응)

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 선행: AI-1/AI-2/패치. 단일 도메인 `ai`, 백엔드 `AiSuggestionService.toImagePart` 중심.
> 한 줄 요약: GMS 게이트웨이가 **큰 요청 본문(base64 이미지)을 거부**(400 "Model not found in request")하므로, LLM에 보내기 전에 이미지를 **긴 변 1024px 리사이즈 + JPEG 재인코딩**해서 payload를 축소한다.

---

## 0. 배경 — 원인 (로그로 확정)

동일 세션 A/B 테스트 로그:
| 케이스 | model | mediaType | base64 길이 | 결과 |
|---|---|---|---|---|
| 아이패드 | gpt-4o | image/png | **234,184** | ❌ GMS 400 "Model not found in request" |
| 반짇고리 | gpt-4o | image/png | **38,288** | ✅ 성공 |

- model 동일(gpt-4o), mediaType 동일(png). **유일한 차이는 payload 크기(base64 길이).**
- 즉 **GMS 요청 본문 크기 한도 초과 → 큰 이미지 거부**. (GMS가 본문 파싱 실패 시 "Model not found"라는 일반 에러로 응답)
- 아이패드 사진은 338×385의 작은 해상도인데도 **PNG라서 175KB** — PNG는 사진에 비효율적. **JPEG 재인코딩만으로 수십 KB로 축소** 가능.

### 정책 (확정)
- LLM 전송용 이미지는 **긴 변 ≤ 1024px**로 다운스케일(작으면 원본 유지, 업스케일 금지) + **JPEG 재인코딩**.
- **원본 이미지는 그대로 둔다** — 이건 AI 추천 요청 경로(`toImagePart`)에서만 적용. 실제 게시글 등록(`POST /api/posts`)의 이미지 저장과 무관.

---

## 1. 목표

| 항목 | 내용 |
|---|---|
| 관련 기능 | `F-AI-01` AI 상품 등록 도우미 — GMS payload 한도 대응(데모 차단 버그 수정) |
| 기술 제약 | **신규 라이브러리 금지** — JDK 내장 `javax.imageio.ImageIO` + `java.awt`(Graphics2D)만 사용 |
| 도메인 분류 | 단순 도메인(계층형) |

---

## 2. 태스크 — T01: `toImagePart` 리사이즈+JPEG 재인코딩

**레이어**: `ai/service`
**파일**: `src/main/java/com/ssafy/nanum/ai/service/AiSuggestionService.java`
**현재**:
```java
private SuggestionRequest.ImagePart toImagePart(MultipartFile image) {
    try {
        return new SuggestionRequest.ImagePart(
            image.getContentType(),
            Base64.getEncoder().encodeToString(image.getBytes())
        );
    } catch (IOException exception) {
        throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
    }
}
```
**변경**: 원본 바이트를 그대로 base64 하지 말고, **디코드 → (필요 시) 리사이즈 → JPEG 인코딩 → base64**.
- 상수(클래스 상단, 튜닝 가능):
  ```java
  private static final int AI_IMAGE_MAX_DIMENSION = 1024;   // 긴 변 상한(px)
  private static final float AI_IMAGE_JPEG_QUALITY = 0.8f;  // GMS 거부 지속 시 0.7로 낮춤
  ```
- 처리 로직:
  1. `BufferedImage src = ImageIO.read(new ByteArrayInputStream(image.getBytes()))`.
  2. **디코드 실패(`src == null`, 예: webp 등 ImageIO 미지원)** → 원본 바이트+원본 contentType 으로 폴백(기존 동작 유지). 로그(WARN) 후 진행.
  3. 리사이즈 배율 계산: `scale = min(1.0, MAX_DIMENSION / (double) max(width, height))`. `scale == 1.0` 이면 그대로(업스케일 안 함).
  4. **JPEG는 알파 미지원** → `BufferedImage dst = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB)`, `Graphics2D` 로 흰 배경 채우고(`fillRect`) `drawImage(src, 0,0,newW,newH,null)` (`RenderingHints` VALUE_INTERPOLATION_BILINEAR 권장).
  5. JPEG 인코딩(품질 지정): `ImageWriter`(`ImageIO.getImageWritersByFormatName("jpeg")`) + `ImageWriteParam` 로 `compressionMode=EXPLICIT`, `compressionQuality=AI_IMAGE_JPEG_QUALITY` → `ByteArrayOutputStream`.
  6. 반환: `new SuggestionRequest.ImagePart("image/jpeg", Base64.getEncoder().encodeToString(jpegBytes))`.
- 예외(`IOException` 등) → 기존대로 `BusinessException(AI_SUGGESTION_FAILED)`.
- `java.awt.headless`: Spring Boot 기본 headless=true 라 서버 환경에서 ImageIO/Graphics2D 정상 동작(추가 설정 불필요, 문제 시 `-Djava.awt.headless=true` 확인).

**완료 기준**:
- [ ] PNG/JPEG 입력이 리사이즈+JPEG 재인코딩되어 base64 길이가 크게 감소.
- [ ] 알파 포함 PNG도 깨짐/검은배경 없이 흰 배경으로 정상 변환.
- [ ] webp 등 디코드 불가 입력은 원본 폴백(폭주/예외 없이 동작).
- [ ] `./gradlew build` 통과.

---

## 3. 태스크 — T02: 검증 후 디버그 로그 정리

**파일**: `src/main/java/com/ssafy/nanum/ai/client/OpenAiCodexClient.java`
- 현재 임시 디버그 로그가 있음(`TODO(debug)` — 요청 model/mediaType/base64Lengths INFO, GMS 응답 body WARN). **이 로그로 먼저 검증**한다:
  - 아이패드 사진 재시도 → `base64Lengths` 가 234,184 → **수만 단위로 감소** + 200 성공 확인.
- 검증 완료 후:
  - 요청 INFO 로그(`AI 요청 model=... base64Lengths=...`)는 **제거 또는 DEBUG 레벨로 강등**.
  - GMS 응답 body WARN 로그는 운영 디버깅에 유용하니 **유지하되**, 본문에 민감정보 없음 확인(현재 GMS 에러 메시지만 → 유지 무방).
**완료 기준**:
- [ ] 재인코딩 후 base64 길이 감소가 로그로 확인됨.
- [ ] 임시 요청 INFO 로그 정리(제거/DEBUG). 키·프롬프트 원문·base64 내용 미노출 유지.

---

## 4. 주의사항
| 함정 | 처리 |
|---|---|
| 신규 라이브러리 | 금지. JDK 내장 `ImageIO`/`Graphics2D` 만 |
| PNG 알파 → JPEG | 흰 배경(`TYPE_INT_RGB` + fillRect) 후 draw. 안 하면 검은 배경 |
| webp 등 미지원 | `ImageIO.read` 가 null → 원본 폴백(예외 금지) |
| 업스케일 | 작은 이미지는 확대 금지(`scale = min(1.0, ...)`) |
| GMS 한도 미상 | 1024px/0.8 로 시작. 큰 사진이 여전히 거부되면 768px/0.7 로 낮춤(상수만 조정, 로그로 base64 길이 확인) |
| 원본 훼손 | 재인코딩은 LLM 전송 사본에만. 실제 게시글 업로드 경로 불변 |

---

## 5. 검증 (Codex 완료 기준)
- [ ] `./gradlew build` 통과.
- [ ] `provider=openai`(GMS): 기존에 실패하던 **큰 PNG(아이패드급, 175KB)** 자동작성 → **200 성공** + description 정상 생성.
- [ ] 작은 이미지(반짇고리급)도 회귀 없이 정상.
- [ ] 알파 PNG 변환 시 배경 깨짐 없음.
- [ ] 디버그 로그에서 base64 길이가 재인코딩 후 감소 확인.
- [ ] 응답·로그에 API 키·프롬프트 원문·base64 내용 없음.

> 리뷰는 별도 패스(`nanum-review`). 배선 변화 없음(메서드 내부 처리만) → `docs/code-graph.md` 갱신 불필요.
