package com.thirdmoira.offer_backend.data.exceptions;

public class InvalidServiceCategoryException extends RuntimeException {
    public InvalidServiceCategoryException(String message) {
        super(message);
    }
}
