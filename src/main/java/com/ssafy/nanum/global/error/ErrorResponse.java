package com.ssafy.nanum.global.error;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
	String code,
	String message,
	String field
) {
	public static ErrorResponse of(ErrorCode errorCode) {
		return new ErrorResponse(errorCode.name(), errorCode.getMessage(), errorCode.getField());
	}

	public static ErrorResponse of(ErrorCode errorCode, String message, String field) {
		return new ErrorResponse(errorCode.name(), message, field);
	}
}
