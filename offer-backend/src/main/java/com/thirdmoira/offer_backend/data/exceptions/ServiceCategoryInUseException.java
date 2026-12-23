package com.thirdmoira.offer_backend.data.exceptions;

public class ServiceCategoryInUseException extends RuntimeException {
    public ServiceCategoryInUseException(String message, Throwable cause) {
        super(message, cause);
    }
}
