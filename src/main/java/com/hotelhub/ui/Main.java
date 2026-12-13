package com.hotelhub.ui;

import com.hotelhub.model.Room;
import com.hotelhub.rooms.DoubleRoomCreator;
import com.hotelhub.rooms.RoomLoader;
import com.hotelhub.rooms.SingleRoomCreator;
import com.hotelhub.rooms.SuiteRoomCreator;

import java.util.Locale;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        RoomLoader loader = new RoomLoader(Map.of(
                "SINGLE", new SingleRoomCreator(),
                "DOUBLE", new DoubleRoomCreator(),
                "SUITE", new SuiteRoomCreator()
        ));

        System.out.println("HotelHub - Hotel Booking System");
        for (Room room : loader.load()) {
            System.out.printf(Locale.ROOT, "%d %s %s%n", room.getNumber(),
                    room.getClass().getSimpleName(), room.getStatus());
        }
    }
}
