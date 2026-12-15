package com.hotelhub.events;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AuditLog implements BookingListener {
    public enum CommandAction { EXECUTE, UNDO, REDO }

    public record CommandEntry(Instant timestamp, String commandName, CommandAction action,
                               Long bookingId, boolean successful, String outcome) {
    }

    private final List<CommandEntry> commands = new ArrayList<>();

    public void recordCommand(CommandEntry entry) {
        commands.add(entry);
    }

    public List<CommandEntry> commandEntries() {
        return List.copyOf(commands);
    }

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
