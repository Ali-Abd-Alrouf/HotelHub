package com.hotelhub.booking;

public class RoomNotAvailableException extends IllegalStateException {
    public RoomNotAvailableException(int roomNumber, String reason) {
        super("Room " + roomNumber + " is unavailable: " + reason);
    }
}
