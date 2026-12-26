package com.trinhminhvi.techshop.exception;

public class ConflictException extends ApiException {
    public ConflictException(ErrorCode errorCode) { super(errorCode); }
    public ConflictException(ErrorCode errorCode, String message) { super(errorCode, message); }
    public ConflictException(ErrorCode errorCode, Throwable cause) { super(errorCode, cause); }
}
