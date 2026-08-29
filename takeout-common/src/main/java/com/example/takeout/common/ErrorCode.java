package com.example.takeout.common;

public enum ErrorCode {
    BAD_REQUEST(40000, "request parameter error"),
    UNAUTHORIZED(40100, "unauthorized"),
    FORBIDDEN(40300, "forbidden"),
    NOT_FOUND(40400, "resource not found"),
    CONFLICT(40900, "resource conflict"),
    PAYLOAD_TOO_LARGE(41300, "payload too large"),
    INTERNAL_ERROR(50000, "internal server error");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
