package com.hotelhub.reporting;

import com.hotelhub.events.BookingEvents;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.rooms.DoubleRoomCreator;
import com.hotelhub.rooms.RoomLoader;
import com.hotelhub.rooms.SingleRoomCreator;
import com.hotelhub.rooms.SuiteRoomCreator;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MonthlyReportOutputTest {
    private final MonthlyReportFormatter formatter = new MonthlyReportFormatter();
    private final MonthlyReportPrinter printer = new MonthlyReportPrinter(formatter);
    private final MonthlyReportExporter exporter = new MonthlyReportExporter(formatter);

    private MonthlyReport sample() {
        var rooms = new InMemoryRoomRepository(new RoomLoader(Map.of(
                "SINGLE", new SingleRoomCreator(),
                "DOUBLE", new DoubleRoomCreator(),
                "SUITE", new SuiteRoomCreator())).load());
        var bookings = new InMemoryBookingRepository();
        Clock clock = Clock.fixed(Instant.parse("2026-03-01T12:00:00Z"), ZoneOffset.UTC);
        var service = new BookingService(bookings, rooms, Main.createPricingService(), clock,
                Main.createPaymentService(), Main.createRefundService(clock), new BookingEvents(System.err));
        Guest guest = new Guest("Dana", new Email("dana@example.com"), null, MembershipLevel.REGULAR);
        YearMonth march = YearMonth.of(2026, 3);
        var paid = service.createBooking(guest, 101, march.atDay(10), march.atDay(13));
        service.pay(paid.getId());
        service.createBooking(guest, 201, march.atDay(10), march.atDay(12));
        return new MonthlyReportService(bookings, rooms).generate(march);
    }

    @Test
    void printsGeneratedReportWithConsistentDecimals() {
        var report = sample();
        var buffer = new ByteArrayOutputStream();
        printer.print(report, new PrintStream(buffer, true, StandardCharsets.UTF_8));
        assertEquals("""
                ================================
                MONTHLY HOTEL REPORT
                Month: 2026-03
                Total rooms: 8
                Days in month: 31
                Booked room-nights: 5
                Occupancy rate: 2.02%
                Revenue: 174.00 USD
                ================================
                """, buffer.toString(StandardCharsets.UTF_8));
        printer.print(report, System.out);
    }

    @Test
    void exportedUtf8BytesMatchPrintedOutput(@TempDir Path directory) throws IOException {
        MonthlyReport report = sample();
        var buffer = new ByteArrayOutputStream();
        printer.print(report, new PrintStream(buffer, true, StandardCharsets.UTF_8));
        Path file = directory.resolve("march.txt");
        exporter.export(report, file);
        assertArrayEquals(buffer.toByteArray(), Files.readAllBytes(file));
        assertEquals(formatter.format(report), Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void propagatesFileWriteFailure(@TempDir Path directory) {
        MonthlyReport report = sample();
        assertThrows(IOException.class, () -> exporter.export(report, directory));
    }
}
