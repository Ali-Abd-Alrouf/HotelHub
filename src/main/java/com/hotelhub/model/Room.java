package com.hotelhub.model;

import java.util.Objects;

public abstract class Room {
    private final int number;
    private RoomStatus status;
    private long visit;

    protected Room(int number, RoomStatus status) {
        this.number = number;
        this.status = Objects.requireNonNull(status, "Room status is required");
    }

    public int getNumber() {
        return number;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public abstract Money calculatePrice(long nights);

    public boolean isBookable() {
        return status != RoomStatus.MAINTENANCE;
    }

    public boolean canCheckIn() {
        return status == RoomStatus.AVAILABLE;
    }

    public void checkIn() {
        transition(RoomStatus.AVAILABLE, RoomStatus.OCCUPIED);
        visit++;
    }

    public long getVisit() {
        return visit;
    }

    public void undoCheckIn(long expectedVisit) {
        requireVisit(expectedVisit);
        transition(RoomStatus.OCCUPIED, RoomStatus.AVAILABLE);
    }

    public void undoCheckOut(long expectedVisit) {
        requireVisit(expectedVisit);
        transition(RoomStatus.DIRTY, RoomStatus.OCCUPIED);
    }

    public void requireVisit(long expectedVisit) {
        if (visit != expectedVisit) {
            throw new IllegalStateException("Room " + number + " has been assigned to another stay");
        }
    }

    public void checkOut() {
        transition(RoomStatus.OCCUPIED, RoomStatus.DIRTY);
    }

    public void markCleaned() {
        transition(RoomStatus.DIRTY, RoomStatus.AVAILABLE);
    }

    private void transition(RoomStatus required, RoomStatus next) {
        if (status != required) {
            throw new RoomStateException(number, status, required);
        }
        status = next;
    }
}
