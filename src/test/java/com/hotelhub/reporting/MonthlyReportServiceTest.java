package com.hotelhub.reporting;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.events.BookingEvents;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.payment.PayFastAdapter;
import com.hotelhub.payment.RefundException;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import com.thirdparty.PayFastClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static com.hotelhub.model.RoomStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class MonthlyReportServiceTest {
    private final YearMonth march = YearMonth.of(2026, 3);
    private final Guest guest = new Guest("Dana", new Email("dana@example.com"), null, MembershipLevel.REGULAR);
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository(List.of(
            new SingleRoom(101, AVAILABLE), new SingleRoom(102, AVAILABLE), new SingleRoom(103, MAINTENANCE)));
    private final PricingService pricing = Main.createPricingService();
    private final MonthlyReportService reports = new MonthlyReportService(bookings, rooms);
    private final BookingService service = workflow(march.atDay(10), Main.createPaymentService());

    private BookingService workflow(LocalDate today, PaymentService payments) {
        Clock clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new BookingService(bookings, rooms, pricing, clock, payments,
                Main.createRefundService(clock), new BookingEvents(System.err));
    }

    private Booking reserve(int number) {
        return service.createBooking(guest, number, march.atDay(10), march.atDay(13));
    }

    @Test
    void rejectsMissingMonth() {
        assertThrows(IllegalArgumentException.class, () -> reports.generate(null));
    }

    @Test
    void emptyBookings() {
        MonthlyReport report = reports.generate(march);
        assertEquals(march, report.month());
        assertEquals(3, report.totalRooms());
        assertEquals(31, report.daysInMonth());
        assertEquals(0, report.bookedRoomNights());
        assertEquals(new BigDecimal("0.00"), report.occupancyPercentage());
        assertEquals(new Money(0), report.revenue());
    }

    @Test
    void emptyInventoryHasZeroOccupancy() {
        var empty = new MonthlyReportService(bookings, new InMemoryRoomRepository(List.of()));
        assertEquals(new BigDecimal("0.00"), empty.generate(march).occupancyPercentage());
    }

    @Test
    void pendingNightsIncludeMaintenanceInCapacityAndExcludeCheckout() {
        reserve(101);
        MonthlyReport report = reports.generate(march);
        assertEquals(3, report.bookedRoomNights());
        assertEquals(new BigDecimal("3.23"), report.occupancyPercentage());
        assertEquals(new Money(0), report.revenue());
    }

    @ParameterizedTest
    @CsvSource({"2024,29", "2025,28"})
    void februaryAcrossBothBoundaries(int year, int days) {
        YearMonth february = YearMonth.of(year, 2);
        service.createBooking(guest, 101, LocalDate.of(year, 1, 31), LocalDate.of(year, 3, 2));
        MonthlyReport report = reports.generate(february);
        assertEquals(days, report.daysInMonth());
        assertEquals(days, report.bookedRoomNights());
        assertEquals(new BigDecimal("33.33"), report.occupancyPercentage());
    }

    @ParameterizedTest
    @CsvSource({"2026-03-30,2026-04-02", "2026-12-30,2027-01-02"})
    void splitsNightsButKeepsRevenueInArrivalMonth(LocalDate start, LocalDate end) {
        Booking booking = service.createBooking(guest, 101, start, end);
        service.pay(booking.getId());
        MonthlyReport first = reports.generate(YearMonth.from(start));
        MonthlyReport next = reports.generate(YearMonth.from(end));
        assertEquals(2, first.bookedRoomNights());
        assertEquals(1, next.bookedRoomNights());
        assertEquals(new Money(174), first.revenue());
        assertEquals(new Money(0), next.revenue());
    }

    @Test
    void adjacentMonthsDoNotContribute() {
        Booking before = service.createBooking(guest, 101, march.atDay(1).minusDays(2), march.atDay(1));
        Booking after = service.createBooking(guest, 102, march.plusMonths(1).atDay(1), march.plusMonths(1).atDay(2));
        service.pay(before.getId());
        service.pay(after.getId());
        assertEquals(0, reports.generate(march).bookedRoomNights());
        assertEquals(new Money(0), reports.generate(march).revenue());
    }

    @Test
    void confirmedCheckedInAndCheckedOutKeepOriginalPriceAfterPolicyChange() {
        Booking booking = reserve(101);
        service.pay(booking.getId());
        pricing.setPolicy(Main.RAMADAN_OFFER);
        MonthlyReport paid = reports.generate(march);
        assertEquals(new Money(174), paid.revenue());
        assertEquals(3, paid.bookedRoomNights());
        service.checkIn(booking.getId());
        assertEquals(paid, reports.generate(march));
        service.checkOut(booking.getId());
        assertEquals(paid, reports.generate(march));
        assertEquals(booking.getTotal(), paid.revenue());
    }

    @Test
    void distinctRoomsCountSeparatelyAndOverlappingRoomNightsCountOnce() {
        Booking first = reserve(101);
        service.pay(first.getId());
        service.checkIn(first.getId());
        service.checkOut(first.getId());
        Booking second = reserve(102);
        service.pay(second.getId());
        service.createBooking(guest, 101, march.atDay(12), march.atDay(14));
        MonthlyReport report = reports.generate(march);
        assertEquals(7, report.bookedRoomNights());
        assertEquals(new BigDecimal("7.53"), report.occupancyPercentage());
        assertEquals(new Money(348), report.revenue());
    }

    @Test
    void noShowAndUnpaidCancellationDoNotCount() {
        Booking absent = reserve(101);
        service.pay(absent.getId());
        service.markNoShow(absent.getId());
        service.cancel(reserve(102).getId());
        MonthlyReport report = reports.generate(march);
        assertEquals(0, report.bookedRoomNights());
        assertEquals(new Money(0), report.revenue());
    }

    @ParameterizedTest
    @CsvSource({"2026-02-28,174", "2026-03-06,87", "2026-03-09,0"})
    void deductsOnlyActualRefundInArrivalMonth(LocalDate cancelledOn, long refund) {
        var early = workflow(cancelledOn, Main.createPaymentService());
        Booking booking = reserve(101);
        early.pay(booking.getId());
        early.cancel(booking.getId());
        assertEquals(new Money(refund), booking.getRefundedAmount());
        MonthlyReport report = reports.generate(march);
        assertEquals(0, report.bookedRoomNights());
        assertEquals(new Money(-refund), report.revenue());
        assertEquals(report, reports.generate(march));
        assertEquals(new Money(0), reports.generate(march.minusMonths(1)).revenue());
        service.pay(reserve(102).getId());
        assertEquals(new Money(174 - refund), reports.generate(march).revenue());
    }

    @Test
    void rejectedRefundLeavesConfirmedRevenueIntact() {
        var failingClient = new PayFastClient() {
            @Override
            public int reverseTxn(String key, long cents) {
                return super.reverseTxn(key, 0);
            }
        };
        var payments = new PaymentService(Map.of("fast", new PayFastAdapter(failingClient, "test")), "fast");
        var early = workflow(march.atDay(1), payments);
        Booking booking = reserve(101);
        early.pay(booking.getId());
        assertThrows(RefundException.class, () -> early.cancel(booking.getId()));
        assertEquals(new Money(174), reports.generate(march).revenue());
    }
}
