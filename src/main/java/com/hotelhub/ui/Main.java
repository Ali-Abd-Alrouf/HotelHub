package com.hotelhub.ui;

import com.hotelhub.acceptance.AcceptanceScenarioRunner;
import com.hotelhub.acceptance.ScenarioFixture;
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
import com.hotelhub.payment.GlobalPayAdapter;
import com.hotelhub.payment.PayFastAdapter;
import com.hotelhub.payment.PaymentGateway;
import com.hotelhub.pricing.AirportPickupDecorator;
import com.hotelhub.pricing.ExtraBedDecorator;
import com.hotelhub.pricing.GoldRefundPolicy;
import com.hotelhub.pricing.LateCheckoutDecorator;
import com.hotelhub.pricing.PricingPolicy;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.pricing.RamadanOfferPolicy;
import com.hotelhub.pricing.StandardPricingPolicy;
import com.hotelhub.pricing.StandardRefundPolicy;
import com.hotelhub.reporting.MonthlyReportExporter;
import com.hotelhub.reporting.MonthlyReportFormatter;
import com.hotelhub.reporting.MonthlyReportPrinter;
import com.hotelhub.reporting.MonthlyReportService;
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

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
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
        var gateways = new LinkedHashMap<String, PaymentGateway>();
        gateways.put("PayFast", new PayFastAdapter(new PayFastClient(), "demo-merchant"));
        gateways.put("GlobalPay", new GlobalPayAdapter(new GlobalPayGateway(), "demo-token"));
        return new PaymentService(gateways, "PayFast");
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
        return createBookingService(bookings, rooms, pricing, clock, housekeeping, audit,
                createPaymentService(), System.out, System.err);
    }

    public static BookingService createBookingService(BookingRepository bookings, RoomRepository rooms,
            PricingService pricing, Clock clock, Housekeeping housekeeping, AuditLog audit,
            PaymentService payments, PrintStream output, PrintStream errors) {
        var events = new BookingEvents(errors);
        events.register(audit);
        events.register(housekeeping);
        events.register(new EmailListener(output));
        events.register(new SmsListener(output));
        return new BookingService(bookings, rooms, pricing, clock, payments,
                createRefundService(clock), events);
    }

    public static void main(String[] args) {
        createConsole(System.in, System.out, System.err, Clock.systemDefaultZone(), Path.of(".")).run();
    }

    public static RoomRepository loadRooms() {
        RoomLoader loader = new RoomLoader(Map.of(
                "SINGLE", new SingleRoomCreator(),
                "DOUBLE", new DoubleRoomCreator(),
                "SUITE", new SuiteRoomCreator()
        ));

        return new InMemoryRoomRepository(loader.load());
    }

    public static ScenarioFixture createScenario(LocalDate today) {
        Clock clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        var rooms = loadRooms();
        BookingRepository bookings = new InMemoryBookingRepository();
        var pricing = createPricingService();
        var payments = createPaymentService();
        var audit = new AuditLog();
        var housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
        var notifications = new ByteArrayOutputStream();
        var output = new PrintStream(notifications, true, StandardCharsets.UTF_8);
        var service = createBookingService(bookings, rooms, pricing, clock, housekeeping, audit,
                payments, output, System.err);
        return new ScenarioFixture(rooms, bookings, pricing, payments, audit, housekeeping,
                notifications, service, new CommandHistory(audit, clock));
    }

    public static ConsoleApplication createConsole(InputStream source, PrintStream out, PrintStream errors,
                                                    Clock clock, Path directory) {
        var rooms = loadRooms();
        var bookings = new InMemoryBookingRepository();
        var pricing = createPricingService();
        var payments = createPaymentService();
        var audit = new AuditLog();
        var housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
        var bookingService = createBookingService(bookings, rooms, pricing, clock, housekeeping, audit,
                payments, out, errors);
        var history = new CommandHistory(audit, clock);

        var input = new ConsoleInput(source, out);
        var policies = new LinkedHashMap<String, PricingPolicy>();
        policies.put("Standard", STANDARD);
        policies.put("Ramadan Offer", RAMADAN_OFFER);
        var formatter = new MonthlyReportFormatter();
        var receptionist = new ReceptionistMenu(input, out, rooms, bookings, bookingService, payments,
                history, housekeeping);
        var manager = new ManagerMenu(input, out, pricing, policies, payments, audit,
                new MonthlyReportService(bookings, rooms), new MonthlyReportPrinter(formatter),
                new MonthlyReportExporter(formatter), directory);
        return new ConsoleApplication(input, out, receptionist, new HousekeepingMenu(input, out, housekeeping),
                manager, new AcceptanceScenarioRunner());
    }
}
