package com.hotelhub.command;

import com.hotelhub.service.BookingService;

import java.util.UUID;

public final class CancelBookingCommand implements Command {
    private final BookingService service;
    private final long id;
    private UUID cancellation;
    private UUID restoredState;

    public CancelBookingCommand(BookingService service, long id) {
        this.service = service;
        this.id = id;
    }

    @Override
    public void execute() {
        cancellation = service.cancel(id);
    }

    @Override
    public void undo() {
        restoredState = service.undoCancellation(id, cancellation);
    }

    @Override
    public void redo() {
        service.requireCurrentState(id, restoredState);
        execute();
    }

    @Override
    public Long bookingId() {
        return id;
    }
}
