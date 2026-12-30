package com.hiera.api.error;

import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Maps domain and persistence exceptions to the stable API error envelope {@code {code, message}}. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(HieraException.class)
    public ResponseEntity<Map<String, Object>> handleHiera(HieraException e) {
        HttpStatus status = switch (e.code()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case DUPLICATE_REQUEST, INVALID_STATE -> HttpStatus.CONFLICT;
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case OUT_OF_STOCK, INSUFFICIENT_STOCK, PRICE_EXPIRED, RISK_REJECTED, REFUND_EXCEEDS_PAID, REFUND_HANDOFF, REFUND_UNRESOLVED ->
                    HttpStatus.UNPROCESSABLE_CONTENT;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status).body(Map.of("code", e.code().name(), "message", e.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateKey(DuplicateKeyException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "code", ErrorCode.DUPLICATE_REQUEST.name(),
                "message", "Duplicate request"));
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
                "code", ErrorCode.INVALID_STATE.name(),
                "message", String.valueOf(e.getMessage())));
    }
}
