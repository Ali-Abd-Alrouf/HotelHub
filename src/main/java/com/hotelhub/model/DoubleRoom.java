package com.hotelhub.model;

public class DoubleRoom extends Room {
    private static final Money NIGHTLY_RATE = new Money(80);
    private static final Money BREAKFAST_FOR_TWO = new Money(10);

    public DoubleRoom(int number, RoomStatus status) {
        super(number, status);
    }

    @Override
    public Money calculatePrice(long nights) {
        return NIGHTLY_RATE.add(BREAKFAST_FOR_TWO).multiply(nights);
    }
}
