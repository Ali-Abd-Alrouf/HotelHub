package com.hotelhub.events;

import java.io.PrintStream;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class BookingEvents {
    private final Set<BookingListener> listeners = new LinkedHashSet<>();
    private final Set<UUID> published = new HashSet<>();
    private final PrintStream errors;

    public BookingEvents(PrintStream errors) {
        this.errors = Objects.requireNonNull(errors);
    }

    public void register(BookingListener listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    public void publish(BookingEvent event) {
        if (!published.add(event.eventId())) {
            return;
        }
        for (BookingListener listener : List.copyOf(listeners)) {
            try {
                listener.onEvent(event);
            } catch (RuntimeException failure) {
                // The operation already succeeded. Continue delivery without retrying it.
                errors.println("Listener " + listener.getClass().getSimpleName() + " failed for booking #"
                        + event.bookingId() + " (" + event.action() + "): " + failure.getClass().getSimpleName());
            }
        }
    }
}
