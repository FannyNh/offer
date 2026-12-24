package com.thirdmoira.offer_backend.data.exceptions;

public class InvalidTaxException extends RuntimeException {
    public InvalidTaxException(String message) {
        super(message);
    }
}
