package com.hotelhub.payment;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.InvalidStateTransitionException;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.booking.RefundService;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.events.BookingEvents;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.model.SuiteRoom;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.hotelhub.model.MembershipLevel.*;
import static com.hotelhub.model.RoomStatus.AVAILABLE;
import static org.junit.jupiter.api.Assertions.*;

class PaymentWorkflowTest {
    // Delegate to the original SDKs while recording calls at the provider boundary.
    private static class FastSpy extends PayFastClient {
        int charges;
        int refunds;
        long chargedCents;
        long refundedCents;
        boolean declineRefund;

        @Override
        public int makeTxn(String key, long cents, String currency) {
            charges++;
            chargedCents = cents;
            assertEquals("USD", currency);
            return super.makeTxn(key, cents, currency);
        }

        @Override
        public int reverseTxn(String key, long cents) {
            refunds++;
            if (declineRefund) {
                return super.reverseTxn(key, 0);
            }
            refundedCents = cents;
            return super.reverseTxn(key, cents);
        }
    }

    private static class GlobalSpy extends GlobalPayGateway {
        int charges;
        int refunds;
        String chargedId;
        String refundedId;
        BigDecimal refundedAmount;

        @Override
        public String charge(String token, BigDecimal amount, String currency, String reference)
                throws GlobalPayException {
            charges++;
            assertEquals("USD", currency);
            chargedId = super.charge(token, amount, currency, reference);
            return chargedId;
        }

        @Override
        public void refund(String token, String id, BigDecimal amount) throws GlobalPayException {
            refunds++;
            refundedId = id;
            refundedAmount = amount;
            super.refund(token, id, amount);
        }
    }

    private final FastSpy fast = new FastSpy();
    private final GlobalSpy global = new GlobalSpy();
    private final PaymentService payments = new PaymentService(Map.of(
            "PayFast", new PayFastAdapter(fast, "demo"),
            "GlobalPay", new GlobalPayAdapter(global, "demo")), "PayFast");
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository(List.of(
            new SingleRoom(101, AVAILABLE), new SuiteRoom(301, AVAILABLE)));
    private final LocalDate march10 = LocalDate.of(2026, 3, 10);

    private BookingService on(int month, int day) {
        LocalDate today = LocalDate.of(2026, month, day);
        Clock clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new BookingService(bookings, rooms, Main.createPricingService(), clock,
                payments, Main.createRefundService(clock), new BookingEvents(System.err));
    }

    private Guest guest(MembershipLevel level) {
        return new Guest("Dana", new Email("dana@example.com"), null, level);
    }

    private Booking p1(BookingService service) {
        Booking booking = service.createBooking(guest(REGULAR), 101, march10, march10.plusDays(3));
        assertEquals(new Money(174), booking.getTotal());
        return booking;
    }

    @Test
    void y1PayFastStoresPaymentAndRejectsDuplicatesBeforeCharging() {
        BookingService service = on(3, 1);
        Booking booking = p1(service);
        PaymentReceipt receipt = service.pay(booking.getId());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertEquals("Booking-" + booking.getId(), receipt.reference());
        assertEquals(new Money(174), receipt.paidAmount());
        assertTrue(receipt.transactionId().isEmpty());
        assertEquals(17400, fast.chargedCents);
        assertEquals("CONFIRMED", booking.getStatus());
        assertEquals(AVAILABLE, booking.getRoom().getStatus());
        assertThrows(InvalidStateTransitionException.class, () -> service.pay(booking.getId()));
        assertEquals(1, fast.charges);
    }

    @Test
    void y2GlobalPayDeclinesThenY3PayFastConfirmsSameBooking() {
        BookingService service = on(10, 1);
        LocalDate start = LocalDate.of(2026, 11, 1);
        Booking booking = service.createBooking(guest(REGULAR), 301, start, start.plusDays(20));
        Money total = booking.getTotal();
        assertEquals(new BigDecimal("3784.50"), total.amount());
        service.selectGateway("GlobalPay");
        var error = assertThrows(PaymentException.class, () -> service.pay(booking.getId()));
        assertTrue(error.getMessage().contains("limit"));
        assertEquals("PENDING", booking.getStatus());
        assertTrue(booking.getPaymentReceipt().isEmpty());
        assertSame(total, booking.getTotal());
        assertEquals(AVAILABLE, booking.getRoom().getStatus());
        assertEquals(1, global.charges);
        assertEquals(0, fast.charges);

        service.selectGateway("PayFast");
        PaymentReceipt receipt = service.pay(booking.getId());
        assertSame(booking, bookings.findById(booking.getId()).orElseThrow());
        assertSame(total, booking.getTotal());
        assertEquals(total, receipt.paidAmount());
        assertEquals(378450, fast.chargedCents);
        assertEquals("CONFIRMED", booking.getStatus());
        assertEquals(AVAILABLE, booking.getRoom().getStatus());
    }

    @ParameterizedTest
    @CsvSource({"1,174,1", "6,87,1", "9,0,0"})
    void r1ThroughR3RefundOriginalPayFastAfterSwitch(int day, int expected, int calls) {
        BookingService service = on(3, day);
        Booking booking = p1(service);
        PaymentReceipt receipt = service.pay(booking.getId());
        service.selectGateway("GlobalPay");
        service.cancel(booking.getId());
        assertEquals("CANCELLED", booking.getStatus());
        assertEquals(new Money(expected), booking.getRefundedAmount());
        assertEquals(expected > 0, booking.hasPositiveRefund());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertEquals(new Money(174), booking.getTotal());
        assertThrows(InvalidStateTransitionException.class, () -> service.cancel(booking.getId()));
        assertEquals(calls, fast.refunds);
        assertEquals(expected * 100L, fast.refundedCents);
        assertEquals(0, global.refunds);
        p1(service);
        assertEquals(2, bookings.findAll().size());
    }

    @Test
    void r4GoldRefundUsesOriginalGlobalPayTransactionAfterSwitch() {
        BookingService service = on(6, 30);
        LocalDate july = LocalDate.of(2026, 7, 1);
        Booking booking = service.createBooking(guest(GOLD), 301, july, july.plusDays(8),
                Set.of(Extra.AIRPORT_PICKUP, Extra.LATE_CHECKOUT), null);
        assertEquals(new BigDecimal("1702.56"), booking.getTotal().amount());
        service.selectGateway("GlobalPay");
        PaymentReceipt receipt = service.pay(booking.getId());
        assertEquals(global.chargedId, receipt.transactionId().orElseThrow());
        service.selectGateway("PayFast");
        service.cancel(booking.getId());
        assertEquals("CANCELLED", booking.getStatus());
        assertEquals(global.chargedId, global.refundedId);
        assertEquals(booking.getTotal().amount(), global.refundedAmount);
        assertEquals(booking.getTotal(), booking.getRefundedAmount());
        assertEquals(1, global.refunds);
        assertEquals(0, fast.refunds);
    }

    @Test
    void r5PendingCancellationNeverContactsProviders() {
        BookingService service = on(3, 1);
        Booking booking = p1(service);
        service.cancel(booking.getId());
        assertEquals("CANCELLED", booking.getStatus());
        assertTrue(booking.getPaymentReceipt().isEmpty());
        assertFalse(booking.hasPositiveRefund());
        assertThrows(InvalidStateTransitionException.class, () -> service.pay(booking.getId()));
        assertEquals(0, fast.charges + fast.refunds + global.charges + global.refunds);
    }

    @Test
    void failedRefundPreservesConfirmationAndRetryRefundsOnlyOnce() {
        BookingService service = on(3, 6);
        Booking booking = p1(service);
        PaymentReceipt receipt = service.pay(booking.getId());
        fast.declineRefund = true;
        var error = assertThrows(RefundException.class, () -> service.cancel(booking.getId()));
        assertFalse(error.getMessage().contains("402"));
        assertEquals("CONFIRMED", booking.getStatus());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertEquals(new Money(174), booking.getTotal());
        assertEquals(new Money(0), booking.getRefundedAmount());
        assertFalse(booking.hasPositiveRefund());
        assertThrows(RoomNotAvailableException.class, () -> p1(service));
        fast.declineRefund = false;
        service.cancel(booking.getId());
        assertEquals(new Money(87), booking.getRefundedAmount());
        assertThrows(InvalidStateTransitionException.class, () -> service.cancel(booking.getId()));
        assertEquals(2, fast.refunds);
        assertEquals(1, fast.charges);
    }

    @Test
    void goldNoShowKeepsPaymentWithoutRefund() {
        BookingService service = on(3, 10);
        Booking booking = service.createBooking(guest(GOLD), 101, march10, march10.plusDays(3));
        PaymentReceipt receipt = service.pay(booking.getId());
        service.markNoShow(booking.getId());
        assertEquals("NO_SHOW", booking.getStatus());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertThrows(InvalidStateTransitionException.class, () -> service.cancel(booking.getId()));
        assertFalse(booking.hasPositiveRefund());
        assertEquals(0, fast.refunds + global.refunds);
    }

    @Test
    void silverSameDayUsesStandardAndSkipsGlobalPayRefund() {
        BookingService service = on(3, 10);
        Booking booking = service.createBooking(guest(SILVER), 101, march10, march10.plusDays(3));
        service.selectGateway("GlobalPay");
        service.pay(booking.getId());
        service.cancel(booking.getId());
        assertEquals("CANCELLED", booking.getStatus());
        assertEquals(new Money(0), booking.getRefundedAmount());
        assertEquals(0, fast.refunds + global.refunds);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 175})
    void unsafePolicyCannotSendInvalidRefund(int proposed) {
        BookingService service = on(3, 1);
        Booking booking = p1(service);
        service.pay(booking.getId());
        Clock clock = Clock.fixed(march10.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        var refunds = new RefundService(clock, Map.of(REGULAR, (paid, days) -> new Money(proposed)));
        assertThrows(RefundException.class, () -> refunds.cancel(booking));
        assertEquals("CONFIRMED", booking.getStatus());
        assertFalse(booking.hasPositiveRefund());
        assertEquals(0, fast.refunds);
    }
}
