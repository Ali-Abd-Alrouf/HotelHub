package com.hotelhub.events;

import java.io.PrintStream;

public final class EmailListener implements BookingListener {
    private final PrintStream output;

    public EmailListener(PrintStream output) {
        this.output = output;
    }

    @Override
    public void onEvent(BookingEvent event) {
        output.println("[EMAIL] To: " + event.email().value());
        output.println("Booking #" + event.bookingId() + " - Room " + event.roomNumber() + " - " + event.newState());
    }
}
