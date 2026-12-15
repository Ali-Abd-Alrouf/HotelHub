package com.hotelhub.repository;

import com.hotelhub.model.Room;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryRoomRepository implements RoomRepository {
    private final Map<Integer, Room> rooms = new LinkedHashMap<>();

    public InMemoryRoomRepository(Collection<Room> initialRooms) {
        for (Room room : initialRooms) {
            if (rooms.putIfAbsent(room.getNumber(), room) != null) {
                throw new IllegalArgumentException("Duplicate room number " + room.getNumber());
            }
        }
    }

    @Override
    public Optional<Room> findByNumber(int number) {
        return Optional.ofNullable(rooms.get(number));
    }

    @Override
    public List<Room> findAll() {
        return List.copyOf(rooms.values());
    }
}
