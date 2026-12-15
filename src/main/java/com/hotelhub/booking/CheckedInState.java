package com.hotelhub.booking;

import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStateException;

final class CheckedInState extends BookingState {
    CheckedInState() {
        super("CHECKED_IN");
    }

    @Override
    BookingState checkOut(Room room) {
        try {
            room.checkOut();
        } catch (RoomStateException e) {
            throw new InvalidStateTransitionException("check out", status(), e.getMessage());
        }
        return new CheckedOutState();
    }
}
