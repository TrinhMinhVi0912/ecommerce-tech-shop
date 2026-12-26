package com.trinhminhvi.techshop.exception;

public class ForbiddenException extends ApiException {
    public ForbiddenException(ErrorCode errorCode) { super(errorCode); }
    public ForbiddenException(ErrorCode errorCode, Throwable cause) { super(errorCode, cause); }
}
