package com.ssafy.nanum.global.error;

public class BusinessException extends RuntimeException {

	private final ErrorCode errorCode;
	private final String field;

	public BusinessException(ErrorCode errorCode) {
		this(errorCode, errorCode.getMessage(), errorCode.getField());
	}

	public BusinessException(ErrorCode errorCode, String message) {
		this(errorCode, message, errorCode.getField());
	}

	public BusinessException(ErrorCode errorCode, String message, String field) {
		super(message);
		this.errorCode = errorCode;
		this.field = field;
	}

	public ErrorCode getErrorCode() {
		return errorCode;
	}

	public String getField() {
		return field;
	}
}
