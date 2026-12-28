package com.tripmint.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final Clock clock;

	public GlobalExceptionHandler(Clock clock) {
		this.clock = clock;
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiError> handleValidation(
			MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		ex.getBindingResult().getFieldErrors().forEach(err ->
				fieldErrors.putIfAbsent(err.getField(), err.getDefaultMessage()));
		return buildError(HttpStatus.BAD_REQUEST, "Validation failed", request, fieldErrors);
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	public ResponseEntity<ApiError> handleMethodValidation(
			HandlerMethodValidationException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		ex.getParameterValidationResults().forEach(result -> {
			String paramName = result.getMethodParameter().getParameterName();
			String key = paramName == null ? "parameter" : paramName;
			result.getResolvableErrors().forEach(err ->
					fieldErrors.putIfAbsent(key, err.getDefaultMessage()));
		});
		return buildError(HttpStatus.BAD_REQUEST, "Validation failed", request, fieldErrors);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiError> handleConstraintViolation(
			ConstraintViolationException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		ex.getConstraintViolations().forEach(v ->
				fieldErrors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
		return buildError(HttpStatus.BAD_REQUEST, "Validation failed", request, fieldErrors);
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	public ResponseEntity<ApiError> handleMissingRequestParam(
			MissingServletRequestParameterException ex,
			HttpServletRequest request) {
		return buildError(
				HttpStatus.BAD_REQUEST,
				"Missing required query parameter",
				request,
				Map.of(ex.getParameterName(), "must not be blank"));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiError> handleTypeMismatch(
			MethodArgumentTypeMismatchException ex,
			HttpServletRequest request) {
		return buildError(
				HttpStatus.BAD_REQUEST,
				"Invalid parameter value",
				request,
				Map.of(ex.getName(), "invalid format or unsupported value"));
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiError> handleUnreadableMessage(
			HttpMessageNotReadableException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.BAD_REQUEST, "Malformed request payload or invalid field format", request, Map.of());
	}

	@ExceptionHandler(ConflictException.class)
	public ResponseEntity<ApiError> handleConflict(
			ConflictException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.CONFLICT, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler(UnauthorizedException.class)
	public ResponseEntity<ApiError> handleUnauthorized(
			UnauthorizedException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.UNAUTHORIZED, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler(TooManyRequestsException.class)
	public ResponseEntity<ApiError> handleTooManyRequests(
			TooManyRequestsException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ApiError> handleIllegalArgument(
			IllegalArgumentException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.BAD_REQUEST, ex.getMessage(), request, Map.of());
	}

	@ExceptionHandler(ExternalProviderException.class)
	public ResponseEntity<ApiError> handleExternalProvider(
			ExternalProviderException ex,
			HttpServletRequest request) {
		log.warn("External flight provider error on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
		return buildError(HttpStatus.BAD_GATEWAY, "Flight provider returned an error", request, Map.of());
	}

	@ExceptionHandler(ProviderTimeoutException.class)
	public ResponseEntity<ApiError> handleProviderTimeout(
			ProviderTimeoutException ex,
			HttpServletRequest request) {
		log.warn("External flight provider timeout on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
		return buildError(HttpStatus.GATEWAY_TIMEOUT, "Flight provider timed out", request, Map.of());
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiError> handleNotFound(
			NoResourceFoundException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.NOT_FOUND, "Resource not found", request, Map.of());
	}

	@ExceptionHandler(NotFoundException.class)
	public ResponseEntity<ApiError> handleResourceNotFound(
			NotFoundException ex,
			HttpServletRequest request) {
		return buildError(HttpStatus.NOT_FOUND, "Resource not found", request, Map.of());
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiError> handleUnexpected(
			Exception ex,
			HttpServletRequest request) {
		log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
		return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request, Map.of());
	}

	private ResponseEntity<ApiError> buildError(
			HttpStatus status,
			String message,
			HttpServletRequest request,
			Map<String, String> fieldErrors) {
		ApiError body = new ApiError(
				clock.instant(),
				status.value(),
				status.getReasonPhrase(),
				message,
				request.getRequestURI(),
				fieldErrors);
		return ResponseEntity.status(status).body(body);
	}
}
