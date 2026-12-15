package com.hotelhub.booking;

import com.hotelhub.model.Guest;
import com.hotelhub.model.Money;
import com.hotelhub.model.Room;
import com.hotelhub.pricing.PricingService;

import java.util.Set;

public final class Booking {
    private final long id;
    private final Guest guest;
    private final Room room;
    private final DateRange dates;
    private final Set<Extra> extras;
    private final String specialRequests;
    private final Money total;

    Booking(long id, Guest guest, Room room, DateRange dates, Set<Extra> extras,
            String specialRequests, PricingService pricing) {
        if (id <= 0) {
            throw new InvalidBookingException("Booking ID must be positive");
        }
        if (guest == null) {
            throw new InvalidBookingException("A guest is required");
        }
        if (room == null) {
            throw new InvalidBookingException("A room is required");
        }
        if (dates == null) {
            throw new InvalidBookingException("Booking dates are required");
        }
        if (!room.isBookable()) {
            throw new RoomNotAvailableException(room.getNumber(), "under maintenance");
        }
        this.id = id;
        this.guest = guest;
        this.room = room;
        this.dates = dates;
        this.extras = Set.copyOf(extras);
        this.specialRequests = specialRequests;
        this.total = pricing.calculateTotal(room, dates, guest.getMembership(), this.extras);
    }

    public Money getTotal() {
        return total;
    }

    public long getId() {
        return id;
    }

    public Guest getGuest() {
        return guest;
    }

    public Room getRoom() {
        return room;
    }

    public DateRange getDates() {
        return dates;
    }

    public Set<Extra> getExtras() {
        return extras;
    }

    public String getSpecialRequests() {
        return specialRequests;
    }
}
