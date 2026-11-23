package com.ssafy.nanum.temperature.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ThanksMessageRequest(
	@NotBlank
	@Size(max = 1000)
	String content
) {
}
