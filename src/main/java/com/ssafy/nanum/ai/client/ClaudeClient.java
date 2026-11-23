package com.ssafy.nanum.ai.client;

import com.ssafy.nanum.ai.client.dto.SuggestionRequest;
import com.ssafy.nanum.ai.client.dto.SuggestionResult;

public interface ClaudeClient {

	SuggestionResult suggest(SuggestionRequest request);
}
