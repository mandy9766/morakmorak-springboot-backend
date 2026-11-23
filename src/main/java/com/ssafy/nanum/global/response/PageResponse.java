package com.ssafy.nanum.global.response;

import java.util.List;

public record PageResponse<T>(
	List<T> content,
	int page,
	int size,
	long totalElements,
	int totalPages,
	boolean hasNext,
	int number,
	boolean last
) {
	public PageResponse {
		content = List.copyOf(content);
	}

	public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
		int totalPages = calculateTotalPages(size, totalElements);
		boolean hasNext = page + 1 < totalPages;
		return new PageResponse<>(content, page, size, totalElements, totalPages, hasNext, page, !hasNext);
	}

	private static int calculateTotalPages(int size, long totalElements) {
		if (size <= 0) {
			throw new IllegalArgumentException("size must be greater than 0");
		}
		return (int) Math.ceil((double) totalElements / size);
	}
}
