package com.hotelhub.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static com.hotelhub.model.RoomStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class RoomTest {
    @Test
    void moneyRoundsHalfUpAndComparesByValue() {
        Money rounded = new Money(new BigDecimal("9.995"));
        assertEquals(new BigDecimal("10.00"), rounded.amount());
        assertEquals(new Money(10), rounded);
        assertEquals(new Money(10).hashCode(), rounded.hashCode());
        assertEquals(new Money(11), rounded.add(new Money(1)));
        assertEquals(new Money(10), rounded);
    }

    @Test
    void singleForThreeNights() {
        assertEquals(new Money(150), new SingleRoom(101, AVAILABLE).calculatePrice(3));
    }

    @Test
    void doubleIncludesBreakfastEveryNight() {
        assertEquals(new Money(180), new DoubleRoom(201, AVAILABLE).calculatePrice(2));
    }

    @Test
    void suiteForEightNights() {
        assertEquals(new Money(1465), new SuiteRoom(301, AVAILABLE).calculatePrice(8));
    }

    @Test
    void welcomeBasketIsChargedOnlyOnce() {
        Room suite = new SuiteRoom(301, AVAILABLE);
        assertEquals(new Money(205), suite.calculatePrice(1));
        assertEquals(new Money(385), suite.calculatePrice(2));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsNonPositiveStays(long nights) {
        assertThrows(InvalidNightsException.class, () -> new SingleRoom(101, AVAILABLE).calculatePrice(nights));
        assertThrows(InvalidNightsException.class, () -> new DoubleRoom(201, AVAILABLE).calculatePrice(nights));
        assertThrows(InvalidNightsException.class, () -> new SuiteRoom(301, AVAILABLE).calculatePrice(nights));
    }

    @Test
    void maintenanceBlocksBookingAndCheckIn() {
        Room room = new SuiteRoom(302, MAINTENANCE);
        assertFalse(room.isBookable());
        assertFalse(room.canCheckIn());
        assertThrows(RoomStateException.class, room::checkIn);
        assertEquals(MAINTENANCE, room.getStatus());
    }

    @Test
    void dirtyRoomAllowsFutureReservationOnly() {
        Room room = new SingleRoom(101, DIRTY);
        assertTrue(room.isBookable());
        assertFalse(room.canCheckIn());
        assertThrows(RoomStateException.class, room::checkIn);
        assertEquals(DIRTY, room.getStatus());
    }

    @Test
    void followsRoomLifecycleAndRejectsInvalidTransitions() {
        Room room = new SingleRoom(101, AVAILABLE);
        assertTrue(room.canCheckIn());
        assertThrows(RoomStateException.class, room::checkOut);
        room.checkIn();
        assertEquals(OCCUPIED, room.getStatus());
        assertFalse(room.canCheckIn());
        assertThrows(RoomStateException.class, room::checkIn);
        assertThrows(RoomStateException.class, room::markCleaned);
        room.checkOut();
        assertEquals(DIRTY, room.getStatus());
        room.markCleaned();
        assertEquals(AVAILABLE, room.getStatus());
    }
}
