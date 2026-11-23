package com.ssafy.nanum.post.dto;

import com.ssafy.nanum.post.domain.Post;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record PostCreateRequest(
	@NotBlank
	@Size(max = 100)
	String title,

	@NotBlank
	String content,

	@NotNull
	Post.TradeType tradeType,

	@NotBlank
	@Size(max = 50)
	String category,

	@Size(max = 100)
	String location,

	Long startPrice,
	Long buyNowPrice,
	LocalDateTime endAt
) {
}
