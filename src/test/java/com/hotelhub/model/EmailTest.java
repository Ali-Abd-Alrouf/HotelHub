package com.hotelhub.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class EmailTest {
    @ParameterizedTest
    @ValueSource(strings = {"ahmad@mail.com", "Ali.Smith+hotel@my-domain.co.uk"})
    void preservesValidAddress(String address) {
        assertEquals(address, new Email(address).value());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "ahmad.mail.com", "@mail.com", "ahmad@", "a b@mail.com",
            "a@ma\til.com", "a@@mail.com", "a..b@mail.com", "a@mail..com", "a@-mail.com"})
    void rejectsInvalidEmail(String address) {
        assertThrows(InvalidEmailException.class, () -> new Email(address));
    }

    @Test
    void comparesByAddress() {
        Email first = new Email("a@mail.com");
        Email second = new Email("a@mail.com");
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertNotEquals(first, new Email("b@mail.com"));
    }
}
