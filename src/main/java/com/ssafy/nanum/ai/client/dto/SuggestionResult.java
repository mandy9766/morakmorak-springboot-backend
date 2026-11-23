package com.ssafy.nanum.ai.client.dto;

import java.util.List;

public record SuggestionResult(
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
}
