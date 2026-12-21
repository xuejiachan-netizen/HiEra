package com.hiera.common.error;

/** Business exception carrying a stable {@link ErrorCode}. */
public class HieraException extends RuntimeException {

    private final ErrorCode code;

    public HieraException(ErrorCode code) {
        this(code, code.defaultMessage());
    }

    public HieraException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }
}
