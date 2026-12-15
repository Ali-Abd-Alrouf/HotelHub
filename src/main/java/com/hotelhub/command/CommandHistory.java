package com.hotelhub.command;

import java.util.ArrayDeque;
import java.util.Deque;

public final class CommandHistory {
    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();

    public void execute(Command command) {
        if (undo.contains(command) || redo.contains(command)) {
            throw new CommandException("This command is already in history");
        }
        command.execute();
        undo.push(command);
        redo.clear();
    }

    public void undo() {
        if (!canUndo()) {
            throw new CommandException("No command to undo");
        }
        undo.peek().undo();
        redo.push(undo.pop());
    }

    public void redo() {
        if (!canRedo()) {
            throw new CommandException("No command to redo");
        }
        redo.peek().redo();
        undo.push(redo.pop());
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }
}
