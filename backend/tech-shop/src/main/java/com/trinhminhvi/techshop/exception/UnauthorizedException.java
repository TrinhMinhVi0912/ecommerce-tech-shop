package com.trinhminhvi.techshop.exception;

public class UnauthorizedException extends ApiException {
    public UnauthorizedException(ErrorCode errorCode) { super(errorCode); }
    public UnauthorizedException(ErrorCode errorCode, Throwable cause) { super(errorCode, cause); }
}
