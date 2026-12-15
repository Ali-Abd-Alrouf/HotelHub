package com.hotelhub.ui;

import com.hotelhub.model.Room;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.rooms.DoubleRoomCreator;
import com.hotelhub.rooms.RoomLoader;
import com.hotelhub.rooms.SingleRoomCreator;
import com.hotelhub.rooms.SuiteRoomCreator;
import com.hotelhub.service.BookingService;

import java.util.Locale;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        RoomLoader loader = new RoomLoader(Map.of(
                "SINGLE", new SingleRoomCreator(),
                "DOUBLE", new DoubleRoomCreator(),
                "SUITE", new SuiteRoomCreator()
        ));

        var rooms = new InMemoryRoomRepository(loader.load());
        var bookings = new InMemoryBookingRepository();
        var bookingService = new BookingService(bookings, rooms);

        System.out.println("HotelHub - Hotel Booking System");
        for (Room room : rooms.findAll()) {
            System.out.printf(Locale.ROOT, "%d %s %s%n", room.getNumber(),
                    room.getClass().getSimpleName(), room.getStatus());
        }
    }
}
