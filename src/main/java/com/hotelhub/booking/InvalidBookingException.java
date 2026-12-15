package com.hotelhub.booking;

public class InvalidBookingException extends IllegalArgumentException {
    public InvalidBookingException(String message) {
        super(message);
    }
}
