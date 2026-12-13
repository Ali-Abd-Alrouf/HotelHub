package com.hotelhub.model;

public class SingleRoom extends Room {
    private static final Money NIGHTLY_RATE = new Money(50);

    public SingleRoom(int number, RoomStatus status) {
        super(number, status);
    }

    @Override
    public Money calculatePrice(long nights) {
        return NIGHTLY_RATE.multiply(nights);
    }
}
