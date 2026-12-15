package com.hotelhub.events;

import com.hotelhub.model.Room;

import java.time.Instant;
import java.util.UUID;

public final class CleaningTask {
    private final UUID id;
    private final long bookingId;
    private final int roomNumber;
    private final Instant createdAt;
    private boolean completed;

    CleaningTask(BookingEvent checkout) {
        // The checkout occurrence identifies this task, even for the same booking on a later redo.
        id = checkout.eventId();
        bookingId = checkout.bookingId();
        roomNumber = checkout.roomNumber();
        createdAt = checkout.timestamp();
    }

    public UUID getId() {
        return id;
    }

    public long getBookingId() {
        return bookingId;
    }

    public int getRoomNumber() {
        return roomNumber;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isCompleted() {
        return completed;
    }

    void complete(Room room) {
        if (completed) {
            throw new CleaningTaskException("Cleaning task " + id + " is already completed");
        }
        if (room.getNumber() != roomNumber) {
            throw new CleaningTaskException("Cleaning task " + id + " requires room " + roomNumber);
        }
        room.markCleaned();
        completed = true;
    }
}
