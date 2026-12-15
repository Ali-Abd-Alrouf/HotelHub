package com.hotelhub.ui;

import com.hotelhub.booking.Extra;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.booking.RefundService;
import com.hotelhub.command.CommandHistory;
import com.hotelhub.events.AuditLog;
import com.hotelhub.events.BookingEvents;
import com.hotelhub.events.EmailListener;
import com.hotelhub.events.Housekeeping;
import com.hotelhub.events.SmsListener;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Room;
import com.hotelhub.payment.GlobalPayAdapter;
import com.hotelhub.payment.PayFastAdapter;
import com.hotelhub.pricing.AirportPickupDecorator;
import com.hotelhub.pricing.ExtraBedDecorator;
import com.hotelhub.pricing.GoldRefundPolicy;
import com.hotelhub.pricing.LateCheckoutDecorator;
import com.hotelhub.pricing.PricingPolicy;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.pricing.RamadanOfferPolicy;
import com.hotelhub.pricing.StandardPricingPolicy;
import com.hotelhub.pricing.StandardRefundPolicy;
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryCleaningTaskRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.repository.RoomRepository;
import com.hotelhub.rooms.DoubleRoomCreator;
import com.hotelhub.rooms.RoomLoader;
import com.hotelhub.rooms.SingleRoomCreator;
import com.hotelhub.rooms.SuiteRoomCreator;
import com.hotelhub.service.BookingService;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;

public class Main {
    public static final PricingPolicy STANDARD = new StandardPricingPolicy();
    public static final PricingPolicy RAMADAN_OFFER = new RamadanOfferPolicy();

    public static PricingService createPricingService() {
        return new PricingService(STANDARD, Map.of(
                Extra.EXTRA_BED, ExtraBedDecorator::new,
                Extra.AIRPORT_PICKUP, AirportPickupDecorator::new,
                Extra.LATE_CHECKOUT, LateCheckoutDecorator::new
        ));
    }

    public static PaymentService createPaymentService() {
        // Demonstration values for the instructor's local SDKs only.
        return new PaymentService(Map.of(
                "PayFast", new PayFastAdapter(new PayFastClient(), "demo-merchant"),
                "GlobalPay", new GlobalPayAdapter(new GlobalPayGateway(), "demo-token")
        ), "PayFast");
    }

    public static RefundService createRefundService(Clock clock) {
        var standard = new StandardRefundPolicy();
        return new RefundService(clock, Map.of(
                MembershipLevel.REGULAR, standard,
                MembershipLevel.SILVER, standard,
                MembershipLevel.GOLD, new GoldRefundPolicy()
        ));
    }

    public static BookingService createBookingService(BookingRepository bookings, RoomRepository rooms,
                                                       PricingService pricing, Clock clock) {
        var housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
        return createBookingService(bookings, rooms, pricing, clock, housekeeping, new AuditLog());
    }

    public static BookingService createBookingService(BookingRepository bookings, RoomRepository rooms,
                                                       PricingService pricing, Clock clock,
                                                       Housekeeping housekeeping, AuditLog audit) {
        var events = new BookingEvents(System.err);
        events.register(audit);
        events.register(housekeeping);
        events.register(new EmailListener(System.out));
        events.register(new SmsListener(System.out));
        return new BookingService(bookings, rooms, pricing, clock, createPaymentService(),
                createRefundService(clock), events);
    }

    public static void main(String[] args) {
        RoomLoader loader = new RoomLoader(Map.of(
                "SINGLE", new SingleRoomCreator(),
                "DOUBLE", new DoubleRoomCreator(),
                "SUITE", new SuiteRoomCreator()
        ));

        var rooms = new InMemoryRoomRepository(loader.load());
        var bookings = new InMemoryBookingRepository();
        var pricing = createPricingService();
        var clock = Clock.systemDefaultZone();
        var audit = new AuditLog();
        var housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
        var bookingService = createBookingService(bookings, rooms, pricing, clock, housekeeping, audit);
        var history = new CommandHistory(audit, clock);

        System.out.println("HotelHub - Hotel Booking System");
        for (Room room : rooms.findAll()) {
            System.out.printf(Locale.ROOT, "%d %s %s%n", room.getNumber(),
                    room.getClass().getSimpleName(), room.getStatus());
        }
    }
}
