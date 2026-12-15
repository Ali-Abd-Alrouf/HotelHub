package com.hotelhub.command;

import com.hotelhub.booking.Booking;
import com.hotelhub.events.Housekeeping;
import com.hotelhub.service.BookingService;

import java.util.UUID;

public final class CheckOutCommand implements Command {
    private final BookingService service;
    private final Housekeeping housekeeping;
    private final long id;
    private UUID checkoutId;
    private Booking original;

    public CheckOutCommand(BookingService service, Housekeeping housekeeping, long id) {
        this.service = service;
        this.housekeeping = housekeeping;
        this.id = id;
    }

    @Override
    public void execute() {
        Booking booking = service.findBooking(id);
        if (original != null && original != booking) {
            throw new CommandException("Cannot check out a replacement booking");
        }
        checkoutId = service.checkOut(id);
        original = booking;
    }

    @Override
    public void undo() {
        service.undoCheckOut(id, checkoutId, housekeeping);
    }

    @Override
    public Long bookingId() {
        return id;
    }
}
