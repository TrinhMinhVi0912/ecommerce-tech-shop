package com.trinhminhvi.techshop.exception;

public class NotFoundException extends ApiException {
    public NotFoundException(ErrorCode errorCode) { super(errorCode); }
    public NotFoundException(ErrorCode errorCode, Throwable cause) { super(errorCode, cause); }
}
