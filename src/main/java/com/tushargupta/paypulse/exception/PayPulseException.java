package com.tushargupta.paypulse.exception;

import org.springframework.http.HttpStatus;

public class PayPulseException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;

    public PayPulseException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
