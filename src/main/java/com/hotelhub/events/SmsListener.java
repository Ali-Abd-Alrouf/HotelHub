package com.hotelhub.events;

import java.io.PrintStream;

public final class SmsListener implements BookingListener {
    private final PrintStream output;

    public SmsListener(PrintStream output) {
        this.output = output;
    }

    @Override
    public void onEvent(BookingEvent event) {
        if (event.phone() == null || event.phone().isBlank()) {
            return;
        }
        output.println("[SMS] To: " + event.phone());
        output.println("Booking #" + event.bookingId() + " - Room " + event.roomNumber() + " - " + event.newState());
    }
}
