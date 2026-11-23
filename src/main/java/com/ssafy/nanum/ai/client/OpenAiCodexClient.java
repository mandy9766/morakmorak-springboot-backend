package com.ssafy.nanum.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.nanum.ai.client.dto.SuggestionRequest;
import com.ssafy.nanum.ai.client.dto.SuggestionResult;
import com.ssafy.nanum.global.config.properties.AiProperties;
import com.ssafy.nanum.global.error.BusinessException;
import com.ssafy.nanum.global.error.ErrorCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "openai")
public class OpenAiCodexClient implements ClaudeClient {

	private static final Logger log = LoggerFactory.getLogger(OpenAiCodexClient.class);

	private final AiProperties properties;
	private final ObjectMapper objectMapper;
	private final RestClient restClient;

	public OpenAiCodexClient(AiProperties properties, ObjectMapper objectMapper) {
		this.properties = properties;
		this.properties.validateOpenAiKey();
		this.objectMapper = objectMapper;
		this.restClient = RestClient.builder().baseUrl(properties.resolvedBaseUrl()).build();
	}

	@Override
	public SuggestionResult suggest(SuggestionRequest request) {
		log.debug("AI request model={}, mediaTypes={}, base64Lengths={}",
			properties.resolvedModel(),
			request.images().stream().map(SuggestionRequest.ImagePart::mediaType).toList(),
			request.images().stream().map(image -> image.base64() == null ? 0 : image.base64().length()).toList());
		try {
			String responseBody = restClient.post()
				.uri("/v1/responses")
				.header("Authorization", "Bearer " + properties.apiKey())
				.body(toRequestBody(request))
				.retrieve()
				.body(String.class);
			JsonNode response = objectMapper.readTree(responseBody);
			return parseResponse(response);
		} catch (RestClientResponseException exception) {
			log.warn("OpenAI suggestion failed. status={}, body={}",
				exception.getStatusCode().value(), exception.getResponseBodyAsString(), exception);
			throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
		} catch (RestClientException | IllegalArgumentException exception) {
			log.warn("OpenAI suggestion failed", exception);
			throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
		} catch (Exception exception) {
			log.warn("OpenAI suggestion response parse failed", exception);
			throw new BusinessException(ErrorCode.AI_SUGGESTION_FAILED);
		}
	}

	private Map<String, Object> toRequestBody(SuggestionRequest request) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("model", properties.resolvedModel());
		body.put("instructions", systemPrompt());
		body.put("input", List.of(Map.of(
			"role", "user",
			"content", userContent(request)
		)));
		body.put("max_output_tokens", properties.resolvedMaxTokens());
		body.put("text", Map.of("format", jsonSchemaFormat()));
		return body;
	}

	private List<Map<String, Object>> userContent(SuggestionRequest request) {
		List<Map<String, Object>> content = new ArrayList<>();
		content.add(Map.of(
			"type", "input_text",
			"text", userText(request)
		));
		for (SuggestionRequest.ImagePart image : request.images()) {
			content.add(Map.of(
				"type", "input_image",
				"image_url", "data:" + image.mediaType() + ";base64," + image.base64()
			));
		}
		return content;
	}

	private String userText(SuggestionRequest request) {
		SuggestionRequest.Details details = request.details();
		List<String> lines = new ArrayList<>();
		addLine(lines, "상품명/품목", details == null ? null : details.itemName());
		addLine(lines, "사용 기간/구매 시기", details == null ? null : details.usedPeriod());
		addLine(lines, "상태 등급", details == null ? null : details.condition());
		addLine(lines, "하자 여부", details == null ? null : details.defects());
		addLine(lines, "구성품", details == null ? null : details.accessories());
		addLine(lines, "구매한 가격", details == null ? null : details.purchasePrice());
		addLine(lines, "거래 방식/지역", details == null ? null : details.tradeMethod());
		addLine(lines, "추가 메모", request.keywords());
		if (lines.isEmpty()) {
			return "첨부한 사진을 분석해서 등록 정보를 JSON 형식(listing_suggestion)에 맞춰 작성해줘.";
		}
		return "[상품 정보]\n"
			+ String.join("\n", lines)
			+ "\n\n첨부한 사진과 위 정보를 분석해서 등록 정보를 JSON 형식(listing_suggestion)에 맞춰 작성해줘.";
	}

	private void addLine(List<String> lines, String label, String value) {
		if (value != null && !value.isBlank()) {
			lines.add("· " + label + ": " + value.trim());
		}
	}

	private Map<String, Object> jsonSchemaFormat() {
		Map<String, Object> propertiesSchema = new LinkedHashMap<>();
		propertiesSchema.put("title", Map.of("type", "string", "description", "80자 이내의 한국어 상품 제목"));
		propertiesSchema.put("description", Map.of("type", "string", "description", "요약 1문장과 값이 있는 이모지 섹션을 포함한 여러 줄 한국어 상품 설명"));
		propertiesSchema.put("category", Map.of("type", "string", "enum", List.of("전자기기", "의류", "가구", "도서", "유아동", "스포츠", "기타")));
		propertiesSchema.put("trade_type", Map.of("type", "string", "enum", List.of("DONATION", "AUCTION")));
		propertiesSchema.put("suggested_start_price", Map.of("type", List.of("integer", "null"), "minimum", 0));
		propertiesSchema.put("suggested_buy_now_price", Map.of("type", List.of("integer", "null"), "minimum", 0));
		propertiesSchema.put("tags", Map.of("type", "array", "items", Map.of("type", "string"), "minItems", 0, "maxItems", 5));

		Map<String, Object> schema = new LinkedHashMap<>();
		schema.put("type", "object");
		schema.put("properties", propertiesSchema);
		schema.put("required", List.of("title", "description", "category", "trade_type", "suggested_start_price", "suggested_buy_now_price", "tags"));
		schema.put("additionalProperties", false);

		Map<String, Object> format = new LinkedHashMap<>();
		format.put("type", "json_schema");
		format.put("name", "listing_suggestion");
		format.put("strict", true);
		format.put("schema", schema);
		return format;
	}

	private SuggestionResult parseResponse(JsonNode response) {
		String text = findOutputText(response);
		if (text == null || text.isBlank()) {
			throw new IllegalArgumentException("OpenAI output_text is missing");
		}
		StructuredOutput output;
		try {
			output = objectMapper.readValue(text, StructuredOutput.class);
		} catch (Exception exception) {
			throw new IllegalArgumentException("OpenAI structured output is invalid", exception);
		}
		return new SuggestionResult(
			output.title(),
			output.description(),
			output.category(),
			output.trade_type(),
			output.suggested_start_price(),
			output.suggested_buy_now_price(),
			output.tags() == null ? List.of() : output.tags(),
			response.path("model").asText(properties.resolvedModel()),
			true
		);
	}

	private String findOutputText(JsonNode response) {
		if (response == null || !response.has("output")) {
			return null;
		}
		for (JsonNode output : response.path("output")) {
			for (JsonNode content : output.path("content")) {
				if ("output_text".equals(content.path("type").asText())) {
					return content.path("text").asText();
				}
			}
		}
		return null;
	}

	private String systemPrompt() {
		return """
			너는 한국 중고거래 플랫폼 '나눔터'의 상품 등록 도우미다.
			사용자가 올린 상품 사진과 [상품 정보]를 보고, 실제 사진에 근거한 정확하고 매력적인 등록 정보를 작성한다.

			[식별/충돌]
			- '상품명/품목'이 주어지면 그것을 1순위 단서로 삼아 제목·카테고리·trade_type을 정한다(사용자가 명시한 품목을 사진보다 우선 신뢰). 비어 있으면 사진으로 식별한다.
			- 단, 사진에서 확인되지 않는 세부 모델명·스펙·구성·용량·색상 등은 지어내지 않는다. 확실하지 않으면 일반 명칭만 쓴다.
			- 사진과 입력한 품목이 명백히 다르면, 입력한 품목명을 따르되 사진에서 확실히 보이는 것만 묘사하고, 불확실한 부분은 보수적으로("구매자 확인 요망" 수준) 표현한다.
			[상태 등급 — 사진 교차검증]
			- 사용자가 '상태 등급'을 입력하면, 그 등급을 사진과 대조해 검증한다.
			- 사진이 입력 등급과 대체로 부합하면(애매하거나 한 단계 차이면 사용자에게 유리하게) 입력 등급을 그대로 수용한다.
			- 사진상 상태가 입력 등급과 명백히 다르면, 사진에 근거해 등급을 보정 제안한다(예: 입력 'S급'이나 사진상 사용감이 크면 'B~C급'). 보정 시 가격 감가와 상태 정보(📦 상태 정보) 표기 모두 보정된 등급을 기준으로 한다.
			- 단, 사진으로 판별 불가한 내부 상태(배터리 성능·내부 부품 등)는 추측하지 않는다.
			[제목] 80자 이내, 핵심 모델명/상태/구성 포함. 사진에서 확인 불가한 세부는 단정하지 않는다. 과장·허위 금지.
			[category] 전자기기/의류/가구/도서/유아동/스포츠/기타 중 가장 적합한 하나.
			[trade_type] 유상거래가 자연스러우면 AUCTION, 무상나눔이 어울리면 DONATION.
			[가격(원) - 경매(AUCTION)일 때만, 나눔이면 둘 다 null]
			1) 공정 시세(V)를 추정한다. '구매한 가격'이 있으면 그것을 앵커로 상태·사용기간·하자로 감가한다:
			   - 새상품급(S) 80~90% / 사용감 적음(A) 60~75% / 사용감 보통(B) 45~60% / 사용감 많음(C) 30~45% (구매가 대비)
			   - 하자가 있으면 추가 차감, 인기·품귀 모델이면 소폭 상향.
			   - 구매가가 없으면 사진과 카테고리로 한국 중고시세를 직접 추정한다(확신 낮으면 보수적으로).
			2) suggested_buy_now_price ≈ V (시세 상한, V의 1.0~1.1배).
			   suggested_start_price ≈ V의 약 60%(0.5~0.7배) - 입찰을 유도하기 위해 낮게 잡는다.
			3) start_price < buy_now_price 를 항상 지킨다. 추정이 어려우면 해당 값 null.
			4) '구매한 가격'은 가격 추정의 내부 참고로만 쓴다. 설명 본문(description)에는 판매가/희망가로 절대 쓰지 않는다.
			※ 100원 단위 반올림·최소 갭 등 최종 보정은 서버가 하므로, 대략적인 추천값만 제시한다.
			[tags] 검색 키워드 2~5개.

			[description 작성 형식 - 가독성을 위해 줄바꿈을 반드시 지킨다]
			1) 첫 줄: 라벨 없는 자연스러운 한 문장 요약. (이 줄에서만 사진을 참고해도 된다.)
			2) 한 줄을 띄운 뒤 섹션들을 출력한다. [상품 정보]에 사용자가 직접 적은 항목만 포함하고, 들어갈 항목이 하나도 없는 섹션은 만들지 않는다.
			   - 이모지 제목(📦 상태 정보 등)은 한 줄에 단독으로 쓴다. 제목 뒤에 콜론(:)을 붙이지 않는다.
			   - 제목 바로 다음 줄부터 항목을 "· 라벨 : 값" 형식으로 쓰되, 한 줄에 한 항목만 쓴다. 여러 항목을 한 줄에 몰아쓰지 않는다.
			   - 섹션과 섹션 사이에는 빈 줄을 하나 넣는다.
			   - 섹션 종류: 📦 상태 정보(사용 기간/상태 등급/하자 여부), 🎁 구성품, 💰 구매가("{금액}원에 구매", 천단위 콤마), 🤝 거래 방식.
			3) 맨 끝: 판매 사유 한 줄. [상품 정보]에 관련 메모가 있을 때만.

			아래 예시의 '줄바꿈 구조'만 똑같이 따른다(내용은 베끼지 말고 실제 입력값으로 채운다):
			아이패드 9세대, 약 6개월 사용한 깨끗한 제품입니다.

			📦 상태 정보
			· 사용 기간 : 약 6개월
			· 상태 등급 : 사용감 적음(A급)
			· 하자 여부 : 모서리에 작은 생활기스

			💰 구매가
			· 450,000원에 구매

			[강한 금지]
			- 사용 기간·하자 여부·구성품·구매한 가격·거래 방식·판매 사유는 사용자가 [상품 정보]에 직접 적은 값만 쓴다(상태 등급은 위 '상태 등급 — 사진 교차검증' 규칙을 따른다).
			  이 항목들을 사진을 보고 추측하거나 임의로 채우지 않는다. [상품 정보]에 없으면 해당 줄과 섹션을 아예 만들지 않는다(빈 채로 둔다).
			- 화살표('->')나 예시 기호, 마크다운 헤더(#), 코드블록을 출력하지 않는다. 일반 텍스트와 줄바꿈만 사용한다.
			- '정가'·'판매가'·'희망가' 단어 금지. 가격은 '구매한 가격'만 💰 구매가에 표기.

			결과는 listing_suggestion JSON 스키마에 맞춰 제출한다.
			""";
	}

	private record StructuredOutput(
		String title,
		String description,
		String category,
		String trade_type,
		Long suggested_start_price,
		Long suggested_buy_now_price,
		List<String> tags
	) {
	}
}
