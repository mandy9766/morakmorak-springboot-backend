package com.ssafy.nanum.global.config.properties;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
	String secret,
	Duration accessValidity,
	Duration refreshValidity
) {
}
