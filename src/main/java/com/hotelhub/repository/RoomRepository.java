package com.hotelhub.repository;

import com.hotelhub.model.Room;

import java.util.List;
import java.util.Optional;

public interface RoomRepository {
    Optional<Room> findByNumber(int number);
    List<Room> findAll();
}
