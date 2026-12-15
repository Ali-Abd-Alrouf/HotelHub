package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.booking.BookingBuilder;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.ui.Main;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DecoratorTest {
    private final SingleRoom room = new SingleRoom(101, RoomStatus.AVAILABLE);
    private final PriceCalculator base = new BasePriceCalculator(room);

    @Test
    void noExtrasUsesRoomOnly() {
        assertEquals(new BigDecimal("150.00"), base.calculate(3));
    }

    @Test
    void bedIsNightly() {
        assertEquals(new BigDecimal("195.00"), new ExtraBedDecorator(base).calculate(3));
    }

    @Test
    void pickupIsOncePerStay() {
        assertEquals(new BigDecimal("170.00"), new AirportPickupDecorator(base).calculate(3));
    }

    @Test
    void lateCheckoutIsOncePerStay() {
        assertEquals(new BigDecimal("175.00"), new LateCheckoutDecorator(base).calculate(3));
    }

    @Test
    void allExtrasCombineInEitherOrder() {
        PriceCalculator first = new ExtraBedDecorator(new AirportPickupDecorator(new LateCheckoutDecorator(base)));
        PriceCalculator second = new LateCheckoutDecorator(new AirportPickupDecorator(new ExtraBedDecorator(base)));
        assertEquals(new BigDecimal("240.00"), first.calculate(3));
        assertEquals(first.calculate(3), second.calculate(3));
    }

    private BookingBuilder builder(long id) {
        Guest guest = new Guest("Dana", new Email("dana@example.com"), null, MembershipLevel.REGULAR);
        return new BookingBuilder(id, Main.createPricingService()).room(room).guest(guest)
                .checkIn(LocalDate.of(2026, 3, 10)).checkOut(LocalDate.of(2026, 3, 13));
    }

    @Test
    void repeatedSelectionsOnlyChargeOnce() {
        var booking = builder(1).extraBed().extraBed().airportPickup().lateCheckout()
                .airportPickup().lateCheckout().build();
        assertEquals(new BigDecimal("278.40"), booking.getTotal().amount());
    }

    @Test
    void requestsHaveNoPrice() {
        assertEquals(builder(1).build().getTotal(), builder(2).specialRequests("Quiet room").build().getTotal());
    }
}
