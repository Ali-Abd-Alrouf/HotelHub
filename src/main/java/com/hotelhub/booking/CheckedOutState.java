package com.hotelhub.booking;

final class CheckedOutState extends BookingState {
    CheckedOutState() {
        super("CHECKED_OUT");
    }

    @Override
    boolean blocksAvailability() {
        return false;
    }
}
