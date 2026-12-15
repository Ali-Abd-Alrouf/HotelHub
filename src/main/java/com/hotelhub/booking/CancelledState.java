package com.hotelhub.booking;

final class CancelledState extends BookingState {
    CancelledState() {
        super("CANCELLED");
    }

    @Override
    boolean blocksAvailability() {
        return false;
    }
}
