package com.ssafy.nanum.global.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(
	String provider,
	String apiKey,
	String model,
	String baseUrl,
	Integer maxTokens
) {

	public String normalizedProvider() {
		return provider == null || provider.isBlank() ? "mock" : provider.trim().toLowerCase();
	}

	public boolean isOpenAi() {
		return "openai".equals(normalizedProvider());
	}

	public String resolvedBaseUrl() {
		if (baseUrl != null && !baseUrl.isBlank()) {
			return baseUrl;
		}
		return "https://api.openai.com";
	}

	public String resolvedModel() {
		if (model != null && !model.isBlank()) {
			return model;
		}
		return isOpenAi() ? "gpt-4.1" : "mock-ai-suggestion";
	}

	public int resolvedMaxTokens() {
		return maxTokens == null || maxTokens <= 0 ? 2048 : maxTokens;
	}

	public void validateOpenAiKey() {
		if (!isOpenAi()) {
			return;
		}
		if (!StringUtils.hasText(apiKey)) {
			throw new IllegalStateException("OPENAI_API_KEY or AI_API_KEY must be configured when app.ai.provider=openai");
		}
	}
}
