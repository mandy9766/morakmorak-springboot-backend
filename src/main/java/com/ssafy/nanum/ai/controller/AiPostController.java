package com.ssafy.nanum.ai.controller;

import com.ssafy.nanum.ai.dto.AiPostSuggestionResponse;
import com.ssafy.nanum.ai.service.AiSuggestionService;
import com.ssafy.nanum.global.security.annotation.AuthMember;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/posts")
public class AiPostController {

	private final AiSuggestionService aiSuggestionService;

	public AiPostController(AiSuggestionService aiSuggestionService) {
		this.aiSuggestionService = aiSuggestionService;
	}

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
		@RequestPart(value = "tradeMethod", required = false) String tradeMethod
	) {
		return ResponseEntity.ok(aiSuggestionService.suggest(
			memberId,
			images,
			keywords,
			itemName,
			usedPeriod,
			condition,
			defects,
			accessories,
			purchasePrice,
			tradeMethod
		));
	}
}
