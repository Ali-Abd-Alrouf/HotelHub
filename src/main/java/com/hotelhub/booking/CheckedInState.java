package com.hotelhub.booking;

import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStateException;

final class CheckedInState extends BookingState {
    private final ConfirmedState previous;
    private final long visit;

    CheckedInState(ConfirmedState previous, long visit) {
        super("CHECKED_IN");
        this.previous = previous;
        this.visit = visit;
    }

    @Override
    boolean countsForRevenue() {
        return true;
    }

    @Override
    BookingState undoCheckIn(Room room) {
        room.undoCheckIn(visit);
        return previous;
    }

    @Override
    BookingState checkOut(Room room) {
        room.requireVisit(visit);
        try {
            room.checkOut();
        } catch (RoomStateException e) {
            throw new InvalidStateTransitionException("check out", status(), e.getMessage());
        }
        return new CheckedOutState(this, visit);
    }
}
