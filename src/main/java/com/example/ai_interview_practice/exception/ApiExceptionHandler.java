package com.example.ai_interview_practice.exception;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleUnexpectedException(Exception exception, WebRequest request) {
		logger.error("Unexpected exception while processing an API request", exception);
		return handleExceptionInternal(exception, null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, request);
	}

	@Override
	protected ResponseEntity<Object> createResponseEntity(
			Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		String message;
		if (status.value() == HttpStatus.GATEWAY_TIMEOUT.value()) {
			message = "An upstream service timed out.";
		} else if (status.is5xxServerError()) {
			message = "An internal server error occurred.";
		} else if (body instanceof ProblemDetail problem && problem.getDetail() != null) {
			message = problem.getDetail();
		} else {
			HttpStatus httpStatus = HttpStatus.resolve(status.value());
			message = httpStatus != null ? httpStatus.getReasonPhrase() : "The request could not be completed.";
		}
		return new ResponseEntity<>(new ApiError(status.value(), message), headers, status);
	}

	public record ApiError(int status, String message) {}
}
