package com.imgservice.transform_service.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(buildError(404, ex.getMessage(),
                        request.getRequestURI()));
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(
            BadRequestException ex,
            HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(buildError(400, ex.getMessage(),
                        request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleAll(
            Exception ex,
            HttpServletRequest request) {
        // Print FULL stack trace so we can see the real error
        log.error("=== FULL ERROR at {} ===",
                request.getRequestURI());
        log.error("Exception type: {}",
                ex.getClass().getName());
        log.error("Exception message: {}", ex.getMessage());
        log.error("Stack trace: ", ex);

        // Also print to System.err directly
        ex.printStackTrace();

        return ResponseEntity.internalServerError()
                .body(buildError(500,
                        // Show real message temporarily for debugging
                        ex.getClass().getSimpleName() + ": " + ex.getMessage(),
                        request.getRequestURI()));
    }

    private Map<String, Object> buildError(
            int status, String message, String path) {
        Map<String, Object> body = new HashMap<>();
        body.put("status", status);
        body.put("message", message);
        body.put("path", path);
        body.put("timestamp", LocalDateTime.now().toString());
        return body;
    }
}