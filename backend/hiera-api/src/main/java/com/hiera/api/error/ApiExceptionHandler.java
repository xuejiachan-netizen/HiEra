package com.hiera.api.error;

import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Maps domain exceptions to the stable API error envelope {@code {code, message}}. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(HieraException.class)
    public ResponseEntity<Map<String, Object>> handleHiera(HieraException e) {
        HttpStatus status = switch (e.code()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case DUPLICATE_REQUEST -> HttpStatus.CONFLICT;
            case QUOTA_EXCEEDED, MERCHANT_NOT_ALLOWED, INVALID_MANDATE -> HttpStatus.UNPROCESSABLE_CONTENT;
            case PROTOCOL_UNSUPPORTED -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status).body(Map.of(
                "code", e.code().name(),
                "message", e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of(
                "code", ErrorCode.INVALID_REQUEST.name(),
                "message", String.valueOf(e.getMessage())));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalState(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "code", ErrorCode.INVALID_REQUEST.name(),
                "message", String.valueOf(e.getMessage())));
    }
}
