package com.hotelhub.booking;

import com.hotelhub.model.Guest;
import com.hotelhub.model.Room;
import com.hotelhub.pricing.PricingService;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

public final class BookingBuilder {
    private final long id;
    private final PricingService pricing;
    private Guest guest;
    private Room room;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private final Set<Extra> extras = EnumSet.noneOf(Extra.class);
    private String specialRequests;

    public BookingBuilder(long id, PricingService pricing) {
        this.id = id;
        this.pricing = pricing;
    }

    public BookingBuilder guest(Guest guest) {
        this.guest = guest;
        return this;
    }

    public BookingBuilder room(Room room) {
        this.room = room;
        return this;
    }

    public BookingBuilder checkIn(LocalDate checkIn) {
        this.checkIn = checkIn;
        return this;
    }

    public BookingBuilder checkOut(LocalDate checkOut) {
        this.checkOut = checkOut;
        return this;
    }

    public BookingBuilder extra(Extra extra) {
        if (extra == null) {
            throw new InvalidBookingException("A selected extra cannot be null");
        }
        extras.add(extra);
        return this;
    }

    public BookingBuilder extraBed() {
        return extra(Extra.EXTRA_BED);
    }

    public BookingBuilder airportPickup() {
        return extra(Extra.AIRPORT_PICKUP);
    }

    public BookingBuilder lateCheckout() {
        return extra(Extra.LATE_CHECKOUT);
    }

    public BookingBuilder specialRequests(String requests) {
        this.specialRequests = requests;
        return this;
    }

    public Booking build() {
        DateRange dates = new DateRange(checkIn, checkOut);
        return new Booking(id, guest, room, dates, extras, specialRequests, pricing);
    }
}
