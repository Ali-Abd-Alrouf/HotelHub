package com.hotelhub.ui;

import com.hotelhub.payment.PaymentException;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.function.IntConsumer;

final class ConsoleInput {
    static final class EndOfInput extends RuntimeException {}

    private final Scanner reader;
    private final PrintStream output;

    ConsoleInput(InputStream input, PrintStream output) {
        this.reader = new Scanner(input, StandardCharsets.UTF_8);
        this.output = output;
    }

    void menu(String title, List<String> options, String zero, IntConsumer action) {
        while (true) {
            output.println("\n========================================");
            output.println(title);
            for (int i = 0; i < options.size(); i++) {
                output.println((i + 1) + ". " + options.get(i));
            }
            output.println("0. " + zero);
            try {
                int choice = number("Select an option");
                if (choice == 0) {
                    return;
                }
                if (choice < 1 || choice > options.size()) {
                    output.println("Invalid menu option.");
                    continue;
                }
                action.accept(choice);
            } catch (IllegalArgumentException | IllegalStateException | PaymentException e) {
                output.println("Error: " + e.getMessage());
            }
        }
    }

    String line(String prompt) {
        output.print(prompt + ": ");
        output.flush();
        if (!reader.hasNextLine()) {
            if (reader.ioException() != null) {
                output.println("Input error: " + reader.ioException().getMessage());
            }
            throw new EndOfInput();
        }
        return reader.nextLine().strip();
    }

    String required(String prompt) {
        String value = line(prompt);
        while (value.isBlank()) {
            output.println("This field is required.");
            value = line(prompt);
        }
        return value;
    }

    int number(String prompt) {
        try {
            return Integer.parseInt(required(prompt));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Enter a whole number (" + prompt.toLowerCase(Locale.ROOT) + ").");
        }
    }

    long bookingId() {
        try {
            return Long.parseLong(required("Booking ID"));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Booking ID must be a whole number.");
        }
    }

    String choose(String prompt, List<String> options) {
        for (int i = 0; i < options.size(); i++) {
            output.println((i + 1) + ". " + options.get(i));
        }
        while (true) {
            String answer = required(prompt);
            for (int i = 0; i < options.size(); i++) {
                if (answer.equals(Integer.toString(i + 1)) || answer.equalsIgnoreCase(options.get(i))) {
                    return options.get(i);
                }
            }
            output.println("Invalid selection. Choose one of the listed options.");
        }
    }

    boolean yes(String prompt) {
        while (true) {
            String answer = line(prompt + " (y/n)");
            if (answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes")) {
                return true;
            }
            if (answer.equalsIgnoreCase("n") || answer.equalsIgnoreCase("no")) {
                return false;
            }
            output.println("Please answer yes or no.");
        }
    }

    LocalDate date(String prompt) {
        try {
            return LocalDate.parse(required(prompt + " (YYYY-MM-DD)"));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Enter a valid date in YYYY-MM-DD format.");
        }
    }

    YearMonth month() {
        try {
            return YearMonth.parse(required("Month (YYYY-MM)"));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Enter a valid month in YYYY-MM format.");
        }
    }
}
