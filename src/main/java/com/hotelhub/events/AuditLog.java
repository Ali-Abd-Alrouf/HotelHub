package com.hotelhub.events;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AuditLog implements BookingListener {
    public record LifecycleEntry(UUID eventId, Instant timestamp, long bookingId, int roomNumber,
                                 BookingEvent.Action action, String previousState, String newState) {
    }

    private final Map<UUID, LifecycleEntry> lifecycle = new LinkedHashMap<>();

    @Override
    public void onEvent(BookingEvent event) {
        lifecycle.putIfAbsent(event.eventId(), new LifecycleEntry(event.eventId(), event.timestamp(),
                event.bookingId(), event.roomNumber(), event.action(), event.previousState(), event.newState()));
    }

    public List<LifecycleEntry> lifecycleEntries() {
        return List.copyOf(lifecycle.values());
    }
}
