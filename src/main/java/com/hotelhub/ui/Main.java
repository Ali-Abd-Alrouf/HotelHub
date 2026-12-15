package com.hotelhub.ui;

import com.hotelhub.booking.Extra;
import com.hotelhub.model.Room;
import com.hotelhub.pricing.AirportPickupDecorator;
import com.hotelhub.pricing.ExtraBedDecorator;
import com.hotelhub.pricing.LateCheckoutDecorator;
import com.hotelhub.pricing.PricingPolicy;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.pricing.RamadanOfferPolicy;
import com.hotelhub.pricing.StandardPricingPolicy;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.rooms.DoubleRoomCreator;
import com.hotelhub.rooms.RoomLoader;
import com.hotelhub.rooms.SingleRoomCreator;
import com.hotelhub.rooms.SuiteRoomCreator;
import com.hotelhub.service.BookingService;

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

    public static void main(String[] args) {
        RoomLoader loader = new RoomLoader(Map.of(
                "SINGLE", new SingleRoomCreator(),
                "DOUBLE", new DoubleRoomCreator(),
                "SUITE", new SuiteRoomCreator()
        ));

        var rooms = new InMemoryRoomRepository(loader.load());
        var bookings = new InMemoryBookingRepository();
        var pricing = createPricingService();
        var bookingService = new BookingService(bookings, rooms, pricing, Clock.systemDefaultZone());

        System.out.println("HotelHub - Hotel Booking System");
        for (Room room : rooms.findAll()) {
            System.out.printf(Locale.ROOT, "%d %s %s%n", room.getNumber(),
                    room.getClass().getSimpleName(), room.getStatus());
        }
    }
}
