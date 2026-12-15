package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.booking.Booking;
import com.hotelhub.booking.Extra;
import com.hotelhub.model.DoubleRoom;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.model.SuiteRoom;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static com.hotelhub.booking.Extra.*;
import static com.hotelhub.model.MembershipLevel.*;
import static com.hotelhub.model.RoomStatus.AVAILABLE;
import static org.junit.jupiter.api.Assertions.*;

class PricingAcceptanceTest {
    private final PricingService pricing = Main.createPricingService();
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository(List.of(
            new SingleRoom(101, AVAILABLE), new DoubleRoom(201, AVAILABLE), new SuiteRoom(301, AVAILABLE)));
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);
    private final BookingService service = Main.createBookingService(bookings, rooms, pricing, clock);

    private Booking reserve(MembershipLevel level, int number, int month, int day, int nights, Extra... extras) {
        Guest guest = new Guest("Lina", new Email("lina@example.com"), null, level);
        LocalDate start = LocalDate.of(2026, month, day);
        return service.createBooking(guest, number, start, start.plusDays(nights), Set.of(extras), null);
    }

    private void assertTotal(String expected, Booking booking) {
        assertEquals(new BigDecimal(expected), booking.getTotal().amount());
    }

    @Test
    void p1SingleWithVat() {
        assertTotal("174.00", reserve(REGULAR, 101, 3, 10, 3));
    }

    @Test
    void p2SilverDoubleWithBed() {
        assertTotal("231.42", reserve(SILVER, 201, 11, 5, 2, EXTRA_BED));
    }

    @Test
    void p3SummerGoldSuiteWithPickupAndLateCheckout() {
        assertTotal("1702.56", reserve(GOLD, 301, 7, 1, 8, AIRPORT_PICKUP, LATE_CHECKOUT));
    }

    @Test
    void p4RamadanDoubleWithVat() {
        pricing.setPolicy(Main.RAMADAN_OFFER);
        assertTotal("266.22", reserve(REGULAR, 201, 2, 15, 3));
    }

    @Test
    void p5SwitchingPoliciesOnlyChangesNewBookings() {
        Booking original = reserve(SILVER, 201, 11, 5, 2, EXTRA_BED);
        pricing.setPolicy(Main.RAMADAN_OFFER);
        assertTotal("231.42", bookings.findById(original.getId()).orElseThrow());
        Booking offer = reserve(SILVER, 201, 11, 7, 2, EXTRA_BED);
        assertTotal("207.06", offer);
        pricing.setPolicy(Main.STANDARD);
        assertTotal("231.42", reserve(SILVER, 201, 11, 9, 2, EXTRA_BED));
        assertTotal("207.06", bookings.findById(offer.getId()).orElseThrow());
    }

    @Test
    void doesNotRoundBeforeVat() {
        // 395 x 0.90 x 0.95 = 337.725. Rounding here would produce 391.77.
        assertTotal("391.76", reserve(SILVER, 101, 3, 10, 7, AIRPORT_PICKUP, LATE_CHECKOUT));
    }

    @Test
    void roundsExactHalfCentUpAfterVat() {
        // 375 x 0.90 x 0.95 x 1.16 = 371.925
        assertTotal("371.93", reserve(SILVER, 101, 3, 10, 7, LATE_CHECKOUT));
    }

    @Test
    void pricingFailureLeavesRepositoryUnchanged() {
        Booking original = reserve(REGULAR, 101, 3, 10, 3);
        pricing.setPolicy((amount, dates, membership) -> {
            throw new IllegalStateException("Policy failed");
        });
        assertThrows(IllegalStateException.class, () -> reserve(REGULAR, 201, 3, 10, 3));
        assertEquals(List.of(original), bookings.findAll());
    }

    @Test
    void calculatesOnceAtCreation() {
        AtomicInteger calls = new AtomicInteger();
        pricing.setPolicy((amount, dates, membership) -> {
            calls.incrementAndGet();
            return Main.STANDARD.apply(amount, dates, membership);
        });
        Booking booking = reserve(REGULAR, 101, 3, 10, 3);
        assertEquals(1, calls.get());
        assertTotal("174.00", booking);
        assertTotal("174.00", bookings.findById(booking.getId()).orElseThrow());
        assertEquals(1, calls.get());
    }
}
