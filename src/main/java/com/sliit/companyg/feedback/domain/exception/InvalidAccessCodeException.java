package com.sliit.companyg.feedback.domain.exception;


public class InvalidAccessCodeException extends RuntimeException {


    public InvalidAccessCodeException(String message) {
        super(message);
    }


    public InvalidAccessCodeException(String message, Throwable cause) {
        super(message, cause);
    }
}
