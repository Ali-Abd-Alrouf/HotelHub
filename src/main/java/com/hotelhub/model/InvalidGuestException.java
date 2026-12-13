package com.hotelhub.model;

public class InvalidGuestException extends IllegalArgumentException {
    public InvalidGuestException(String message) {
        super(message);
    }
}
