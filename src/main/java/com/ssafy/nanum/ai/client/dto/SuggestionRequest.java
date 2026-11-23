package com.ssafy.nanum.ai.client.dto;

import java.util.List;

public record SuggestionRequest(
	List<ImagePart> images,
	String keywords,
	Details details
) {

	public record ImagePart(String mediaType, String base64) {
	}

	public record Details(
		String itemName,
		String usedPeriod,
		String condition,
		String defects,
		String accessories,
		String purchasePrice,
		String tradeMethod
	) {
	}
}
