package com.hotelhub.command;

import com.hotelhub.booking.Booking;
import com.hotelhub.service.BookingService;

import java.util.UUID;

public final class CheckInCommand implements Command {
    private final BookingService service;
    private final long id;
    private UUID checkedInState;
    private Booking original;

    public CheckInCommand(BookingService service, long id) {
        this.service = service;
        this.id = id;
    }

    @Override
    public void execute() {
        Booking booking = service.findBooking(id);
        if (original != null && original != booking) {
            throw new CommandException("Cannot check in a replacement booking");
        }
        checkedInState = service.checkIn(id);
        original = booking;
    }

    @Override
    public void undo() {
        service.undoCheckIn(id, checkedInState);
    }

    @Override
    public Long bookingId() {
        return id;
    }
}
