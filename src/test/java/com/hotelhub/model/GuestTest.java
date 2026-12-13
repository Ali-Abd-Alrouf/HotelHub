package com.hotelhub.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class GuestTest {
    private final Email email = new Email("ahmad@mail.com");

    @ParameterizedTest
    @EnumSource(MembershipLevel.class)
    void preservesGuestDetailsForEachMembership(MembershipLevel level) {
        Guest guest = new Guest("Ahmad", email, "+970 123-456", level);
        assertEquals("Ahmad", guest.getName());
        assertEquals(email, guest.getEmail());
        assertTrue(guest.hasPhone());
        assertEquals("+970 123-456", guest.getPhone());
        assertEquals(level, guest.getMembership());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void treatsMissingOrBlankPhoneAsAbsent(String phone) {
        Guest guest = new Guest("Ahmad", email, phone, MembershipLevel.REGULAR);
        assertFalse(guest.hasPhone());
        assertNull(guest.getPhone());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void requiresName(String name) {
        assertThrows(InvalidGuestException.class,
                () -> new Guest(name, email, null, MembershipLevel.GOLD));
    }

    @Test
    void requiresEmail() {
        assertThrows(InvalidGuestException.class,
                () -> new Guest("Ahmad", null, null, MembershipLevel.SILVER));
    }

    @Test
    void requiresMembership() {
        assertThrows(InvalidGuestException.class, () -> new Guest("Ahmad", email, null, null));
    }
}
