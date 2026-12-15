package com.hotelhub.booking;

import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;

final class CheckedOutState extends BookingState {
    private final CheckedInState previous;
    private final long visit;

    CheckedOutState(CheckedInState previous, long visit) {
        super("CHECKED_OUT");
        this.previous = previous;
        this.visit = visit;
    }

    @Override
    boolean countsForRevenue() {
        return true;
    }

    @Override
    void validateCheckoutUndo(Room room) {
        room.requireVisit(visit);
        if (room.getStatus() != RoomStatus.DIRTY) {
            throw new InvalidBookingException("Cannot undo checkout after cleaning or room reassignment");
        }
    }

    @Override
    BookingState undoCheckOut(Room room) {
        room.undoCheckOut(visit);
        return previous;
    }

    @Override
    boolean blocksAvailability() {
        return false;
    }
}
