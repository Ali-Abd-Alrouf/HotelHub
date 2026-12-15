package com.hotelhub.events;

import com.hotelhub.model.Email;

import java.time.Instant;
import java.util.UUID;

public record BookingEvent(UUID eventId, long bookingId, Email email, String phone, int roomNumber,
                           String previousState, String newState, Action action, Instant timestamp) {
    public enum Action {
        CREATED, PAYMENT_CONFIRMED, CHECKED_IN, CHECKED_OUT, CANCELLED, NO_SHOW,
        CREATION_UNDONE, CREATION_RESTORED, CHECK_IN_UNDONE, CHECK_OUT_UNDONE, CANCELLATION_UNDONE
    }
}
