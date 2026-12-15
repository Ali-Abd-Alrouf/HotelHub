package com.hotelhub.booking;

public class InvalidStateTransitionException extends IllegalStateException {
    InvalidStateTransitionException(String operation, String status, String reason) {
        super("Cannot " + operation + " while booking is " + status + ": " + reason);
    }
}
