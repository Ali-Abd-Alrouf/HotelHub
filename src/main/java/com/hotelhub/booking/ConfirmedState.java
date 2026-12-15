package com.hotelhub.booking;

import com.hotelhub.model.Room;

import java.time.LocalDate;
import java.util.function.BooleanSupplier;

final class ConfirmedState extends BookingState {
    ConfirmedState() {
        super("CONFIRMED");
    }

    @Override
    boolean countsForRevenue() {
        return true;
    }

    @Override
    BookingState cancel(BooleanSupplier refund) {
        if (refund == null || !refund.getAsBoolean()) {
            throw new InvalidStateTransitionException("cancel", status(), "refund handling incomplete");
        }
        return new CancelledState(this);
    }

    @Override
    BookingState checkIn(Room room, LocalDate arrival, LocalDate today) {
        if (!arrival.equals(today)) {
            throw new InvalidStateTransitionException("check in", status(), "arrival date is " + arrival);
        }
        if (!room.canCheckIn()) {
            throw new InvalidStateTransitionException("check in", status(), "room is " + room.getStatus());
        }
        room.checkIn();
        return new CheckedInState(this, room.getVisit());
    }

    @Override
    BookingState markNoShow(LocalDate arrival, LocalDate today) {
        if (today.isBefore(arrival)) {
            throw new InvalidStateTransitionException("mark no-show", status(), "arrival date is " + arrival);
        }
        return new NoShowState();
    }
}
