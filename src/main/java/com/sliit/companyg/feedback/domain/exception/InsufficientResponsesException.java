package com.sliit.companyg.feedback.domain.exception;


public class InsufficientResponsesException extends RuntimeException {

    private final int actualResponses;
    private final int minimumRequired;


    public InsufficientResponsesException(String message, int actualResponses, int minimumRequired) {
        super(message);
        this.actualResponses = actualResponses;
        this.minimumRequired = minimumRequired;
    }


    public int getActualResponses() {
        return actualResponses;
    }


    public int getMinimumRequired() {
        return minimumRequired;
    }
}
