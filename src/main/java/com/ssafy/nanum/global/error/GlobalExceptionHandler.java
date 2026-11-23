package com.ssafy.nanum.global.error;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Comparator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException exception) {
		ErrorCode errorCode = exception.getErrorCode();
		return ResponseEntity
			.status(errorCode.getStatus())
			.body(ErrorResponse.of(errorCode, exception.getMessage(), exception.getField()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException exception) {
		FieldError fieldError = exception.getBindingResult()
			.getFieldErrors()
			.stream()
			.min(Comparator.comparing(FieldError::getField))
			.orElse(null);
		String message = fieldError == null ? ErrorCode.VALIDATION_FAILED.getMessage() : fieldError.getDefaultMessage();
		String field = fieldError == null ? null : fieldError.getField();
		return validationFailed(message, field);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException exception) {
		ConstraintViolation<?> violation = exception.getConstraintViolations()
			.stream()
			.min(Comparator.comparing(v -> v.getPropertyPath().toString()))
			.orElse(null);
		String message = violation == null ? ErrorCode.VALIDATION_FAILED.getMessage() : violation.getMessage();
		String field = violation == null ? null : violation.getPropertyPath().toString();
		return validationFailed(message, field);
	}

	@ExceptionHandler({
		MethodArgumentTypeMismatchException.class,
		HttpMessageNotReadableException.class,
		IllegalArgumentException.class
	})
	public ResponseEntity<ErrorResponse> handleBadRequest(Exception exception) {
		return validationFailed(ErrorCode.VALIDATION_FAILED.getMessage(), null);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> handleException(Exception exception) {
		log.error("Unhandled exception", exception);
		return ResponseEntity
			.status(ErrorCode.INTERNAL_ERROR.getStatus())
			.body(ErrorResponse.of(ErrorCode.INTERNAL_ERROR));
	}

	private ResponseEntity<ErrorResponse> validationFailed(String message, String field) {
		return ResponseEntity
			.status(ErrorCode.VALIDATION_FAILED.getStatus())
			.body(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, message, field));
	}
}
