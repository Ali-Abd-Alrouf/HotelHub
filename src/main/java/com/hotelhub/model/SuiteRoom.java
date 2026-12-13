package com.hotelhub.model;

public class SuiteRoom extends Room {
    private static final Money NIGHTLY_RATE = new Money(150);
    private static final Money BUTLER_SERVICE = new Money(30);
    private static final Money WELCOME_BASKET = new Money(25);

    public SuiteRoom(int number, RoomStatus status) {
        super(number, status);
    }

    @Override
    public Money calculatePrice(long nights) {
        return NIGHTLY_RATE.add(BUTLER_SERVICE).multiply(nights).add(WELCOME_BASKET);
    }
}
