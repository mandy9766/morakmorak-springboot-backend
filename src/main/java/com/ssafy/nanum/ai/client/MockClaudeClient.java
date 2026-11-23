package com.ssafy.nanum.ai.client;

import com.ssafy.nanum.ai.client.dto.SuggestionRequest;
import com.ssafy.nanum.ai.client.dto.SuggestionResult;
import com.ssafy.nanum.global.config.properties.AiProperties;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockClaudeClient implements ClaudeClient {

	private final AiProperties properties;

	public MockClaudeClient(AiProperties properties) {
		this.properties = properties;
	}

	@Override
	public SuggestionResult suggest(SuggestionRequest request) {
		SuggestionRequest.Details details = request.details();
		String itemName = details == null ? "" : details.itemName();
		String keyword = request.keywords() == null || request.keywords().isBlank()
			? "상품"
			: request.keywords().trim();
		String titleSeed = hasText(itemName) ? itemName.trim() : keyword;
		String shortKeyword = titleSeed.length() > 40 ? titleSeed.substring(0, 40) : titleSeed;
		return new SuggestionResult(
			shortKeyword + " 등록 초안",
			mockDescription(details),
			"기타",
			"AUCTION",
			null,
			null,
			List.of("데모", "AI초안"),
			properties.resolvedModel(),
			false
		);
	}

	private String mockDescription(SuggestionRequest.Details details) {
		String itemName = details == null ? "" : details.itemName();
		StringBuilder description = new StringBuilder(
			hasText(itemName)
				? itemName.trim() + " 정보를 바탕으로 작성한 데모용 초안입니다."
				: "첨부한 사진과 입력 정보를 바탕으로 작성한 데모용 초안입니다."
		);
		if (hasText(details == null ? null : details.usedPeriod())
			|| hasText(details == null ? null : details.condition())
			|| hasText(details == null ? null : details.defects())) {
			description.append("\n\n📦 상태 정보");
			appendLine(description, "사용 기간", details.usedPeriod());
			appendLine(description, "상태 등급", details.condition());
			appendLine(description, "하자 여부", details.defects());
		}
		if (hasText(details == null ? null : details.accessories())) {
			description.append("\n\n🎁 구성품");
			appendLine(description, "포함 품목", details.accessories());
		}
		if (hasText(details == null ? null : details.purchasePrice())) {
			description.append("\n\n💰 구매가");
			description.append("\n· ").append(details.purchasePrice().trim()).append("에 구매");
		}
		if (hasText(details == null ? null : details.tradeMethod())) {
			description.append("\n\n🤝 거래 방식");
			appendLine(description, "거래 방식/지역", details.tradeMethod());
		}
		if (description.indexOf("\n\n") < 0) {
			description.append("\n\n📦 상태 정보\n· 실제 상태와 구성품을 확인해 필요한 내용을 수정해 주세요.");
		}
		return description.toString();
	}

	private void appendLine(StringBuilder builder, String label, String value) {
		if (hasText(value)) {
			builder.append("\n· ").append(label).append(" : ").append(value.trim());
		}
	}

	private boolean hasText(String value) {
		return value != null && !value.isBlank();
	}
}
