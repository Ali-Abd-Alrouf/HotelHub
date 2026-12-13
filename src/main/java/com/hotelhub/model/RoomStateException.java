package com.hotelhub.model;

public class RoomStateException extends IllegalStateException {
    public RoomStateException(int number, RoomStatus actual, RoomStatus required) {
        super("Room " + number + " is " + actual + ". Required status is " + required);
    }
}
