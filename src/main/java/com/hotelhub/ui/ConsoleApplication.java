package com.hotelhub.ui;

import java.io.PrintStream;
import java.util.List;

public final class ConsoleApplication {
    private final ConsoleInput input;
    private final PrintStream out;
    private final ReceptionistMenu receptionist;
    private final HousekeepingMenu housekeeping;
    private final ManagerMenu manager;

    ConsoleApplication(ConsoleInput input, PrintStream out, ReceptionistMenu receptionist,
                       HousekeepingMenu housekeeping, ManagerMenu manager) {
        this.input = input;
        this.out = out;
        this.receptionist = receptionist;
        this.housekeeping = housekeeping;
        this.manager = manager;
    }

    public void run() {
        try {
            input.menu("HOTELHUB - Hotel Booking System", List.of("Receptionist", "Housekeeping", "Manager"),
                    "Exit", option -> {
                        switch (option) {
                            case 1 -> receptionist.run();
                            case 2 -> housekeeping.run();
                            case 3 -> manager.run();
                        }
                    });
        } catch (ConsoleInput.EndOfInput end) {
            out.println("End of input.");
        }
        out.println("Goodbye.");
    }
}
