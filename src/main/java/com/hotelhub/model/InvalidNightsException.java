package com.hotelhub.model;

public class InvalidNightsException extends IllegalArgumentException {
    public InvalidNightsException(long nights) {
        super("Number of nights must be positive, got " + nights);
    }
}
