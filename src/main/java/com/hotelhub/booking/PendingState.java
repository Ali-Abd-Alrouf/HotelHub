package com.hotelhub.booking;

import java.util.function.BooleanSupplier;

final class PendingState extends BookingState {
    PendingState() {
        super("PENDING");
    }

    @Override
    boolean countsForOccupancy() {
        return blocksAvailability();
    }

    @Override
    void requireRemovable() {
        // Only an unpaid pending reservation may be removed.
    }

    @Override
    BookingState pay(BooleanSupplier charge) {
        if (!charge.getAsBoolean()) {
            throw new InvalidStateTransitionException("pay", status(), "payment failed");
        }
        return new ConfirmedState();
    }

    @Override
    BookingState cancel(BooleanSupplier refund) {
        return new CancelledState(this);
    }
}
