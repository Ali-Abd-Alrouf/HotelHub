package com.hotelhub.rooms;

public class RoomLoadingException extends RuntimeException {
    public RoomLoadingException(String message) {
        super(message);
    }

    public RoomLoadingException(String message, Throwable cause) {
        super(message, cause);
    }
}
