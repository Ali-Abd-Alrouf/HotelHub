package com.hotelhub.repository;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.InvalidBookingException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryBookingRepository implements BookingRepository {
    private final Map<Long, Booking> bookings = new LinkedHashMap<>();
    private long lastId;

    @Override
    public long nextId() {
        lastId = Math.incrementExact(lastId);
        return lastId;
    }

    @Override
    public void save(Booking booking) {
        if (bookings.putIfAbsent(booking.getId(), booking) != null) {
            throw new InvalidBookingException("Duplicate booking ID " + booking.getId());
        }
        lastId = Math.max(lastId, booking.getId());
    }

    @Override
    public Optional<Booking> findById(long id) {
        return Optional.ofNullable(bookings.get(id));
    }

    @Override
    public List<Booking> findAll() {
        return List.copyOf(bookings.values());
    }

    @Override
    public void remove(long id) {
        bookings.remove(id);
    }
}
