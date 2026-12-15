package com.hotelhub.command;

public class CommandException extends IllegalStateException {
    public CommandException(String message) {
        super(message);
    }
}
