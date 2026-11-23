package com.ssafy.nanum.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PostUpdateRequest(
	@NotBlank
	@Size(max = 100)
	String title,

	@NotBlank
	String content,

	@NotBlank
	@Size(max = 50)
	String category,

	@Size(max = 100)
	String location,

	List<Long> keepImageIds
) {
	public List<Long> keepImageIds() {
		return keepImageIds == null ? List.of() : List.copyOf(keepImageIds);
	}
}
