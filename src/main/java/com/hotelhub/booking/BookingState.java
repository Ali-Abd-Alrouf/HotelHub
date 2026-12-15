package com.hotelhub.booking;

import com.hotelhub.model.Room;

import java.time.LocalDate;
import java.util.function.BooleanSupplier;

abstract class BookingState {
    private final String status;

    BookingState(String status) {
        this.status = status;
    }

    final String status() {
        return status;
    }

    boolean blocksAvailability() {
        return true;
    }

    BookingState pay(BooleanSupplier charge) {
        throw rejected("pay");
    }

    BookingState cancel(BooleanSupplier refund) {
        throw rejected("cancel");
    }

    BookingState checkIn(Room room, LocalDate arrival, LocalDate today) {
        throw rejected("check in");
    }

    BookingState checkOut(Room room) {
        throw rejected("check out");
    }

    BookingState markNoShow(LocalDate arrival, LocalDate today) {
        throw rejected("mark no-show");
    }

    private InvalidStateTransitionException rejected(String operation) {
        return new InvalidStateTransitionException(operation, status, "operation not allowed");
    }
}
