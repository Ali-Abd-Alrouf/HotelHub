package com.hotelhub.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class ConsoleApplicationTest {
    @TempDir Path directory;
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);

    private String run(String... lines) {
        var source = new ByteArrayInputStream((String.join("\n", lines) + "\n").getBytes(UTF_8));
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        Main.createConsole(source, new PrintStream(output, true, UTF_8),
                new PrintStream(errors, true, UTF_8), clock, directory).run();
        String text = output.toString(UTF_8).replace("\r\n", "\n");
        assertEquals("", errors.toString(UTF_8));
        assertTrue(text.endsWith("Goodbye.\n"), text);
        return text;
    }

    private String booking(int room, String start, String end) {
        return String.join("\n", "2", "Dana", "dana@example.com", "", "1", Integer.toString(room),
                start, end, "n", "n", "n", "");
    }

    private String today(int room) {
        return booking(room, "2026-03-10", "2026-03-13");
    }

    private void contains(String output, String... expected) {
        for (String value : expected) {
            assertTrue(output.contains(value), () -> "Missing " + value + "\n" + output);
        }
    }

    private int occurrences(String output, String value) {
        return (output.length() - output.replace(value, "").length()) / value.length();
    }

    @Test
    void navigatesAllRolesAndEmptyLists() {
        String output = run("3", "5", "0", "1", "3", "9", "10", "0", "2", "1", "0", "3", "1", "5", "0", "0");
        contains(output, "HOTELHUB", "RECEPTIONIST", "HOUSEKEEPING", "MANAGER", "No bookings.",
                "No command available for UNDO", "No command available for REDO", "No pending cleaning tasks.",
                "Pricing policy: Standard", "Payment provider: PayFast", "Audit log is empty.",
                "UNDO | History | Failed:", "REDO | History | Failed:");
        assertFalse(output.contains("End of input"));
    }

    @Test
    void eofDuringCreationDoesNotSaveOrLoop() {
        String output = run("1", "2", "Dana");
        contains(output, "End of input.");
        assertFalse(output.contains("Booking created."));
    }

    @Test
    void showsEightLoadedRooms() {
        String output = run("1", "1", "0", "0");
        for (int number : List.of(101, 102, 103, 201, 202, 203, 301, 302)) {
            contains(output, String.valueOf(number));
        }
        contains(output, "SingleRoom", "DoubleRoom", "SuiteRoom", "MAINTENANCE");
        assertEquals(7, occurrences(output, "AVAILABLE"));
    }

    @Test
    void recoversFromInvalidMenuAndIdentifiers() {
        String output = run("bad", "8", "1", "4", "abc", "4", "999", "3", "0", "0");
        contains(output, "whole number", "Invalid menu option", "Booking ID must be",
                "Booking 999 not found", "No bookings.");
    }

    @Test
    void validatesGuestDatesAndDateOrder() {
        String output = run("1", "2", "", "Dana", "ahmad.mail.com",
                "2", "Dana", "dana@example.com", "", "1", "101", "2026-02-30",
                booking(101, "2026-03-13", "2026-03-10"), today(101), "0", "0");
        contains(output, "This field is required", "Expected an email address", "Enter a valid date",
                "Check-out must be after check-in", "Booking created.");
        assertEquals(1, occurrences(output, "[EMAIL]"));
    }

    @Test
    void validatesChoicesAndCreatesWithAllExtrasWithoutPaying() {
        String output = run("1", "2", "Dana", "dana@example.com", "0590000000", "unknown", "REGULAR",
                "101", "2026-03-10", "2026-03-13", "maybe", "yes", "y", "Y", "Quiet room", "3", "0", "0");
        contains(output, "Invalid selection", "Please answer yes or no", "Booking #1 | Dana | Room 101 | PENDING",
                "Check-in 2026-03-10 | Check-out 2026-03-13 | Nights 3 | Total 278.40 USD",
                "EXTRA_BED", "AIRPORT_PICKUP", "LATE_CHECKOUT", "Special requests: Quiet room");
        assertEquals(1, occurrences(output, "[EMAIL]"));
        assertEquals(1, occurrences(output, "[SMS]"));
        assertFalse(output.contains("CONFIRMED"));
    }

    @Test
    void rejectsOverlapMaintenanceAndUnknownRoom() {
        String output = run("1", today(101), today(101), today(302), today(999), "0", "0");
        contains(output, "overlapping dates", "under maintenance", "room not found");
        assertEquals(1, occurrences(output, "Booking created."));
    }

    @Test
    void sharedLifecycleHousekeepingAndAuditWithoutDuplicateObservers() {
        String output = run("2", "0", "3", "0", "1", today(101), "5", "1", "4", "1", "5", "1", "6", "1",
                "0", "2", "1", "2", "99", "2", "1", "1", "0", "1", "1", "3", "0", "3", "5", "0", "0");
        contains(output, "Cannot check in while booking is PENDING", "Payment successful via PayFast",
                "Room 101 | Booking #1 | Task", "Choose a listed task", "Cleaning completed. Room 101 is AVAILABLE.",
                "No pending cleaning tasks.", "Booking #1 | Dana | Room 101 | CHECKED_OUT",
                "PAYMENT_CONFIRMED | PENDING -> CONFIRMED", "CHECKED_IN -> CHECKED_OUT",
                "EXECUTE | CheckOutCommand | Completed", "Failed: Cannot check in");
        assertTrue(output.matches("(?s).*101 +SingleRoom +AVAILABLE.*"));
        assertEquals(4, occurrences(output, "[EMAIL]"));
        assertFalse(output.contains("[SMS]"));
    }

    @Test
    void dirtyRoomBlocksArrivalUntilHousekeepingCompletes() {
        String output = run("1", today(101), "4", "1", "5", "1", "6", "1", today(101), "4", "2", "5", "2",
                "0", "2", "2", "1", "0", "1", "5", "2", "0", "0");
        contains(output, "room is DIRTY", "Cleaning completed", "Booking #2 | Dana | Room 101 | CHECKED_IN");
    }

    @Test
    void providerDeclineCanBeRetriedOnSameBooking() {
        String output = run("3", "3", "2", "0", "1", booking(301, "2026-11-01", "2026-11-21"),
                "4", "1", "3", "0", "3", "3", "1", "0", "1", "4", "1", "0", "0");
        contains(output, "Payment provider: GlobalPay", "Payment declined: transaction limit exceeded",
                "3784.50 USD", "Payment successful via PayFast", "Room 301 | CONFIRMED");
        assertEquals(2, occurrences(output, "Room 301 | PENDING"));
    }

    @Test
    void originalGlobalPayRefundAndRefusedUndo() {
        String output = run("3", "3", "2", "0", "1", booking(101, "2026-03-20", "2026-03-23"),
                "4", "1", "0", "3", "3", "1", "0", "1", "7", "1", "9", "3", "0", "0");
        contains(output, "Payment successful via GlobalPay", "Transaction ID: GP-", "Payment provider: PayFast",
                "Refunded 174.00 USD", "Refund provider: GlobalPay", "refund has already been issued",
                "Room 101 | CANCELLED");
    }

    @Test
    void noShowUsesServiceAndDoesNotCreateCleaningTask() {
        String output = run("1", today(101), "4", "1", "8", "1", "0", "2", "1", "0", "0");
        contains(output, "Room 101 | NO_SHOW", "No pending cleaning tasks.");
        assertFalse(output.contains("Refunded"));
    }

    @Test
    void multiLevelUndoRedoPersistsAcrossRoles() {
        String output = run("1", today(101), "4", "1", "5", "1", "6", "1", "9", "9", "3",
                "0", "2", "1", "0", "1", "10", "10", "0", "2", "1", "0", "3", "5", "0", "0");
        assertEquals(2, occurrences(output, "Undo successful."));
        assertEquals(2, occurrences(output, "Redo successful."));
        contains(output, "No pending cleaning tasks.", "Room 101 | Booking #1 | Task",
                "UNDO | CheckInCommand", "REDO | CheckOutCommand");
        assertEquals(1, occurrences(output, "Room 101 | Booking #1 | Task"));
    }

    @Test
    void creationAndCancellationEnterHistory() {
        String output = run("1", today(101), "7", "1", "9", "9", "3", "10", "10", "3", "0", "3", "5", "0", "0");
        contains(output, "No bookings.", "Room 101 | CANCELLED", "UNDO | CancelBookingCommand",
                "UNDO | CreateBookingCommand", "REDO | CreateBookingCommand", "REDO | CancelBookingCommand");
    }

    @Test
    void policyChangeOnlyAffectsNewBookings() {
        String output = run("1", today(101), "0", "3", "2", "2", "0", "1", today(102), "3", "0", "3", "1", "0", "0");
        assertEquals(2, occurrences(output, "Pricing policy: Ramadan Offer"));
        assertEquals(2, occurrences(output, "Total 174.00 USD"));
        assertEquals(2, occurrences(output, "Total 147.90 USD"));
    }

    @Test
    void invalidMonthRecoveryAndUtf8ReportExport() throws IOException {
        String output = run("1", today(101), "4", "1", "0", "3", "4", "2026-13", "4", "2026-03", "y", "0", "0");
        Path file = directory.resolve("report-2026-03.txt");
        String report = Files.readString(file, UTF_8);
        contains(output, "Enter a valid month", report, "Report saved to " + file.toAbsolutePath().normalize());
        contains(report, "Month: 2026-03", "Booked room-nights: 3", "Revenue: 174.00 USD");
    }

    @Test
    void failedExportReturnsToManager() throws IOException {
        Files.createDirectory(directory.resolve("report-2026-03.txt"));
        String output = run("3", "4", "2026-03", "yes", "1", "0", "0");
        contains(output, "Could not export report", "Pricing policy: Standard");
    }
}
