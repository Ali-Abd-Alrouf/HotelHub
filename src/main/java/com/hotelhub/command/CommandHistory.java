package com.hotelhub.command;

import com.hotelhub.events.AuditLog;
import com.hotelhub.events.AuditLog.CommandAction;
import com.hotelhub.events.AuditLog.CommandEntry;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

public final class CommandHistory {
    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();
    private final AuditLog audit;
    private final Clock clock;

    public CommandHistory(AuditLog audit, Clock clock) {
        this.audit = audit;
        this.clock = clock;
    }

    public void execute(Command command) {
        perform(command, CommandAction.EXECUTE, () -> {
            if (undo.contains(command) || redo.contains(command)) {
                throw new CommandException("This command is already in history");
            }
            command.execute();
        });
        undo.push(command);
        redo.clear();
    }

    public void undo() {
        Command command = undo.peek();
        perform(command, CommandAction.UNDO, () -> command.undo());
        redo.push(undo.pop());
    }

    public void redo() {
        Command command = redo.peek();
        perform(command, CommandAction.REDO, () -> command.redo());
        undo.push(redo.pop());
    }

    private void perform(Command command, CommandAction action, Runnable operation) {
        Instant timestamp = clock.instant();
        if (command == null) {
            String reason = "No command available for " + action;
            audit.recordCommand(new CommandEntry(timestamp, "History", action, null, false, reason));
            throw new CommandException(reason);
        }
        String name = command.getClass().getSimpleName();
        try {
            operation.run();
        } catch (RuntimeException failure) {
            audit.recordCommand(new CommandEntry(timestamp, name, action, command.bookingId(),
                    false, failure.getMessage()));
            throw failure;
        }
        audit.recordCommand(new CommandEntry(timestamp, name, action, command.bookingId(), true, "Completed"));
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }
}
