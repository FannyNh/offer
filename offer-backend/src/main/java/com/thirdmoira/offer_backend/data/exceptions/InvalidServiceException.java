package com.thirdmoira.offer_backend.data.exceptions;

public class InvalidServiceException extends RuntimeException {
    public InvalidServiceException(String message) {
        super(message);
    }
}
