package com.signalx.alert.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(AlertNotFoundException.class)
	public ResponseEntity<Map<String, String>> handleAlertNotFound(AlertNotFoundException exception) {
		return ResponseEntity.status(404).body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException exception) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		exception.getBindingResult().getFieldErrors().forEach(error ->
			fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", "Validation failed");
		body.put("fields", fieldErrors);
		return ResponseEntity.badRequest().body(body);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<Map<String, String>> handleMalformedBody(HttpMessageNotReadableException exception) {
		return ResponseEntity.badRequest().body(Map.of("error", "Malformed or invalid request body"));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<Map<String, String>> handleInvalidParameter(
			MethodArgumentTypeMismatchException exception) {
		return ResponseEntity.badRequest().body(Map.of(
			"error", "Invalid value for path parameter: " + exception.getName()));
	}
}
