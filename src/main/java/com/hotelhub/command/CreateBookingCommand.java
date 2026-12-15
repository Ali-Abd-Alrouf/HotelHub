package com.hotelhub.command;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.Extra;
import com.hotelhub.model.Guest;
import com.hotelhub.service.BookingService;

import java.time.LocalDate;
import java.util.Set;

public final class CreateBookingCommand implements Command {
    private final BookingService service;
    private final Guest guest;
    private final int roomNumber;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final Set<Extra> extras;
    private final String requests;
    private Booking created;

    public CreateBookingCommand(BookingService service, Guest guest, int roomNumber,
                                LocalDate checkIn, LocalDate checkOut, Set<Extra> extras, String requests) {
        this.service = service;
        this.guest = guest;
        this.roomNumber = roomNumber;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.extras = extras == null ? Set.of() : Set.copyOf(extras);
        this.requests = requests;
    }

    @Override
    public void execute() {
        if (created != null) {
            throw new CommandException("Booking already created by this command");
        }
        created = service.createBooking(guest, roomNumber, checkIn, checkOut, extras, requests);
    }

    @Override
    public void undo() {
        service.undoCreation(created);
    }

    @Override
    public void redo() {
        service.restoreCreation(created);
    }

    @Override
    public Long bookingId() {
        return created == null ? null : created.getId();
    }
}
