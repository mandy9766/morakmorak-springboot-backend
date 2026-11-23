package com.ssafy.nanum.global.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.pg")
public record PgProperties(
	String provider,
	String secretKey,
	String clientKey,
	String baseUrl
) {

	public String normalizedProvider() {
		return provider == null || provider.isBlank() ? "mock" : provider.trim().toLowerCase();
	}

	public boolean isToss() {
		return "toss".equals(normalizedProvider());
	}

	public String exposedClientKey() {
		return clientKey == null ? "" : clientKey;
	}

	public String resolvedBaseUrl() {
		return baseUrl == null || baseUrl.isBlank() ? "https://api.tosspayments.com" : baseUrl;
	}

	public void validateTossKeys() {
		if (!isToss()) {
			return;
		}
		if (!StringUtils.hasText(secretKey)) {
			throw new IllegalStateException("APP_PG_SECRET_KEY must be configured when app.pg.provider=toss");
		}
		if (!StringUtils.hasText(clientKey)) {
			throw new IllegalStateException("APP_PG_CLIENT_KEY must be configured when app.pg.provider=toss");
		}
	}
}
