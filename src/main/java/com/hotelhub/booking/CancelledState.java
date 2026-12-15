package com.hotelhub.booking;

final class CancelledState extends BookingState {
    private final BookingState previous;

    CancelledState(BookingState previous) {
        super("CANCELLED");
        this.previous = previous;
    }

    @Override
    BookingState undoCancellation() {
        return previous;
    }

    @Override
    boolean blocksAvailability() {
        return false;
    }
}
