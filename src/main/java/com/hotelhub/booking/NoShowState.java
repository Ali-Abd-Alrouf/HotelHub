package com.hotelhub.booking;

final class NoShowState extends BookingState {
    NoShowState() {
        super("NO_SHOW");
    }

    @Override
    boolean blocksAvailability() {
        return false;
    }
}
