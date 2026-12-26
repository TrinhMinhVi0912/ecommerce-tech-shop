package com.trinhminhvi.techshop.exception;

public class BadRequestException extends ApiException {
    public BadRequestException(ErrorCode errorCode) { super(errorCode); }
    public BadRequestException(ErrorCode errorCode, String message) { super(errorCode, message); }
    public BadRequestException(ErrorCode errorCode, Throwable cause) { super(errorCode, cause); }
}
