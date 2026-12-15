package com.hotelhub.repository;

import com.hotelhub.booking.Booking;

import java.util.List;
import java.util.Optional;

public interface BookingRepository {
    long nextId();
    void save(Booking booking);
    Optional<Booking> findById(long id);
    List<Booking> findAll();
    void remove(long id);
}
