package com.imgservice.image_service.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // 404 — resource not found
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(buildError(404, ex.getMessage(),
                        request.getRequestURI(), null));
    }

    // 400 — bad request (invalid file type etc.)
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(
            BadRequestException ex,
            HttpServletRequest request) {
        return ResponseEntity
                .badRequest()
                .body(buildError(400, ex.getMessage(),
                        request.getRequestURI(), null));
    }

    // 400 — @Valid annotation failures
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(),
                    error.getDefaultMessage());
        }

        return ResponseEntity
                .badRequest()
                .body(buildError(400, "Validation failed",
                        request.getRequestURI(), fieldErrors));
    }

    // 413 — file too large
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxSize(
            MaxUploadSizeExceededException ex,
            HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(buildError(413,
                        "File size exceeds maximum limit of 10MB",
                        request.getRequestURI(), null));
    }

    // 500 — catch all unexpected errors
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleAll(
            Exception ex,
            HttpServletRequest request) {
        log.error("Unexpected error at {}: {}",
                request.getRequestURI(), ex.getMessage(), ex);
        return ResponseEntity
                .internalServerError()
                .body(buildError(500,
                        "An unexpected error occurred",
                        request.getRequestURI(), null));
    }

    private Map<String, Object> buildError(
            int status,
            String message,
            String path,
            Map<String, String> errors) {

        Map<String, Object> body = new HashMap<>();
        body.put("status", status);
        body.put("message", message);
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("path", path);
        body.put("errors", errors);
        return body;
    }
}