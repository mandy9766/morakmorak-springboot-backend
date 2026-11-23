package com.ssafy.nanum.ai.dto;

import com.ssafy.nanum.ai.client.dto.SuggestionResult;
import java.util.List;

public record AiPostSuggestionResponse(
	String title,
	String description,
	String category,
	String tradeType,
	Long suggestedStartPrice,
	Long suggestedBuyNowPrice,
	List<String> tags,
	String model,
	boolean generated
) {

	public static AiPostSuggestionResponse from(SuggestionResult result) {
		return new AiPostSuggestionResponse(
			result.title(),
			result.description(),
			result.category(),
			result.tradeType(),
			result.suggestedStartPrice(),
			result.suggestedBuyNowPrice(),
			result.tags(),
			result.model(),
			result.generated()
		);
	}
}
