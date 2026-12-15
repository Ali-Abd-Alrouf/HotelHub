package com.hotelhub.command;

public interface Command {
    void execute();
    void undo();

    default void redo() {
        execute();
    }

    Long bookingId();
}
