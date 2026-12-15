package com.hotelhub.ui;

import com.hotelhub.events.CleaningTask;
import com.hotelhub.events.Housekeeping;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

final class HousekeepingMenu {
    private final ConsoleInput input;
    private final PrintStream out;
    private final Housekeeping housekeeping;

    HousekeepingMenu(ConsoleInput input, PrintStream out, Housekeeping housekeeping) {
        this.input = input;
        this.out = out;
        this.housekeeping = housekeeping;
    }

    void run() {
        input.menu("HOUSEKEEPING", List.of("View cleaning tasks", "Complete cleaning task"), "Back",
                option -> {
                    if (option == 1) {
                        listTasks();
                    } else {
                        complete();
                    }
                });
    }

    private List<CleaningTask> listTasks() {
        var tasks = housekeeping.pendingTasks();
        if (tasks.isEmpty()) {
            out.println("No pending cleaning tasks.");
        }
        for (int i = 0; i < tasks.size(); i++) {
            CleaningTask task = tasks.get(i);
            out.printf(Locale.ROOT, "%d. Room %d | Booking #%d | Task %s%n",
                    i + 1, task.getRoomNumber(), task.getBookingId(), task.getId());
        }
        return tasks;
    }

    private void complete() {
        var tasks = listTasks();
        if (tasks.isEmpty()) {
            return;
        }
        String choice = input.required("Pending task number or task UUID");
        UUID id;
        try {
            if (choice.contains("-")) {
                id = UUID.fromString(choice);
            } else {
                int index = Integer.parseInt(choice);
                id = tasks.get(index - 1).getId();
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            throw new IllegalArgumentException("Choose a listed task number or enter a valid task UUID.");
        }
        housekeeping.completeTask(id);
        out.println("Cleaning completed. Room " + housekeeping.findTask(id).getRoomNumber() + " is AVAILABLE.");
    }
}
