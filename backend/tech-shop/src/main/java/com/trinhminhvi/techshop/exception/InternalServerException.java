package com.trinhminhvi.techshop.exception;

public class InternalServerException extends ApiException {
    public InternalServerException(ErrorCode errorCode) { super(errorCode); }
    public InternalServerException(ErrorCode errorCode, Throwable cause) { super(errorCode, cause); }
}
