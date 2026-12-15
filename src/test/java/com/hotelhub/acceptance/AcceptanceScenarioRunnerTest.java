package com.hotelhub.acceptance;

import com.hotelhub.ui.Main;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class AcceptanceScenarioRunnerTest {
    private final AcceptanceScenarioRunner runner = new AcceptanceScenarioRunner();

    @Test
    void allAppendixOutcomesAppearOnceAndAreCompared() {
        var results = runner.run();
        assertEquals(24, results.size());
        assertEquals(List.of("P1", "P2", "P3", "P4", "P5", "Y1", "Y2", "Y3",
                "R1", "R2", "R3", "R4", "R5", "L1", "L2", "L3", "L4", "L5",
                "L6", "L7", "L8", "U1", "U2", "U3"), results.stream().map(ScenarioResult::id).toList());
        for (var result : results) {
            assertTrue(result.passed(), result::toString);
            assertEquals(result.expected(), result.actual());
            assertFalse(new ScenarioResult(result.id(), result.description(), result.expected(),
                    result.actual() + " changed", false).passed());
        }
        Map<String, String> actual = results.stream().collect(Collectors.toMap(ScenarioResult::id, ScenarioResult::actual));
        assertEquals("174.00 USD", actual.get("P1"));
        assertEquals("231.42 USD", actual.get("P2"));
        assertEquals("1702.56 USD", actual.get("P3"));
        assertEquals("266.22 USD", actual.get("P4"));
        assertEquals(actual.get("P2"), actual.get("P5"));
        assertEquals("PayFast 174.00 USD, CONFIRMED", actual.get("Y1"));
        assertEquals("3784.50 USD, GlobalPay payment failed: DECLINED: over limit, PENDING", actual.get("Y2"));
        assertEquals("PayFast 3784.50 USD, CONFIRMED", actual.get("Y3"));
        assertEquals("174.00 USD, CANCELLED", actual.get("R1"));
        assertEquals("87.00 USD, CANCELLED", actual.get("R2"));
        assertEquals("0.00 USD, CANCELLED", actual.get("R3"));
        assertEquals("1702.56 USD, CANCELLED", actual.get("R4"));
        assertEquals("PENDING -> CANCELLED, paid=false, refund=0.00 USD", actual.get("R5"));
        assertTrue(actual.get("L1").contains("overlapping dates"));
        assertEquals("2 bookings, second PENDING", actual.get("L2"));
        assertTrue(actual.get("L3").contains("302 is unavailable: under maintenance"));
        assertTrue(actual.get("L4").contains("Cannot check in while booking is PENDING"));
        assertEquals("CHECKED_OUT, DIRTY, tasks=1, email=4, SMS=4, audit=4", actual.get("L5"));
        assertEquals("AVAILABLE, completed=true, pending=0", actual.get("L6"));
        assertEquals("CONFIRMED, email=1, SMS=0", actual.get("L7"));
        assertTrue(actual.get("L8").contains("Expected an email address"));
        assertEquals("CHECKED_IN, OCCUPIED, tasks=0", actual.get("U1"));
        assertEquals("CHECKED_OUT, DIRTY, tasks=1, fresh=true", actual.get("U2"));
        assertTrue(actual.get("U3").endsWith("refund has already been issued, CANCELLED, 174.00 USD -> 174.00 USD"));
    }

    @Test
    void unexpectedExceptionAndMismatchAreReportedAndNextCaseRuns() {
        var results = List.of(
                ScenarioResult.evaluate("P1", "Price", "174", () -> "175"),
                ScenarioResult.evaluate("L1", "Rejection", "Unexpected java.lang.IllegalStateException: broken",
                        () -> { throw new IllegalStateException("broken"); }),
                ScenarioResult.evaluate("P2", "Next", "ok", () -> "ok"));
        var output = new ByteArrayOutputStream();
        runner.printResults(results, new PrintStream(output, true, UTF_8));
        String text = output.toString(UTF_8);
        assertTrue(text.contains("Actual:   175"));
        assertTrue(text.contains("Actual:   Unexpected java.lang.IllegalStateException: broken"));
        assertEquals(2, text.lines().filter("Result:   FAIL"::equals).count());
        assertEquals(1, text.lines().filter("Result:   PASS"::equals).count());
        assertTrue(text.contains("Failed IDs: P1, L1"));
        assertTrue(text.contains("Pricing:           1/2"));
        assertTrue(text.contains("Total:             1/3"));
    }

    @Test
    void sameRunnerCanBeReused() {
        assertEquals(runner.run(), runner.run());
    }

    private String session(Path directory, String... lines) {
        var input = new ByteArrayInputStream((String.join("\n", lines) + "\n").getBytes(UTF_8));
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        var clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);
        Main.createConsole(input, new PrintStream(output, true, UTF_8), new PrintStream(errors, true, UTF_8),
                clock, directory).run();
        assertEquals("", errors.toString(UTF_8));
        return output.toString(UTF_8).replace("\r\n", "\n");
    }

    @Test
    void optionFourReturnsToAnEmptyApplication(@TempDir Path directory) {
        String output = session(directory, "4", "1", "3", "0", "2", "1", "0", "3", "5", "0", "0");
        assertTrue(output.contains("4. Run acceptance scenarios"));
        assertEquals(24, output.lines().filter("Result:   PASS"::equals).count());
        assertTrue(output.contains("Total:             24/24"));
        assertTrue(output.contains("No bookings."));
        assertTrue(output.contains("No pending cleaning tasks."));
        assertTrue(output.contains("Audit log is empty."));
        assertTrue(output.endsWith("Goodbye.\n"));
    }

    @Test
    void twoRunsLeaveLiveSessionAndUndoHistoryIntact(@TempDir Path directory) {
        String output = session(directory,
                "3", "2", "2", "3", "2", "0",
                "1", "2", "Dana", "dana@example.com", "", "1", "102", "2026-03-10", "2026-03-13",
                "n", "n", "n", "", "4", "1", "5", "1", "6", "1", "0",
                "2", "1", "0", "3", "5", "0",
                "4", "4",
                "3", "5", "1", "0", "2", "1", "0", "1", "3", "1", "9", "3", "0", "2", "1", "0", "0");
        String[] runs = output.split("HOTELHUB ACCEPTANCE SCENARIOS");
        assertEquals(3, runs.length);
        String menu = "HOTELHUB - Hotel Booking System";
        assertEquals(runs[1].split(menu)[0], runs[2].split(menu)[0]);
        assertEquals(48, output.lines().filter("Result:   PASS"::equals).count());
        String before = runs[0].split("Booking lifecycle\n")[1].split("\n===")[0];
        String after = runs[2].split("Booking lifecycle\n")[1].split("\n===")[0];
        assertEquals(before, after);
        String task = runs[0].lines().filter(line -> line.contains("Room 102 | Booking #1 | Task")).findFirst().orElseThrow();
        assertTrue(runs[2].contains(task));
        assertTrue(runs[2].contains("Pricing policy: Ramadan Offer\nPayment provider: GlobalPay"));
        assertTrue(runs[2].contains("Booking #1 | Dana | Room 102 | CHECKED_OUT\nCheck-in 2026-03-10 | Check-out 2026-03-13 | Nights 3 | Total 147.90 USD"));
        assertTrue(runs[2].matches("(?s).*102 +SingleRoom +DIRTY.*"));
        assertTrue(runs[2].contains("Undo successful."));
        assertTrue(runs[2].contains("Booking #1 | Dana | Room 102 | CHECKED_IN"));
        assertTrue(runs[2].contains("No pending cleaning tasks."));
        assertTrue(output.endsWith("Goodbye.\n"));
    }
}
