package com.hotelhub.pricing;

import com.hotelhub.model.Money;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RefundPolicyTest {
    @ParameterizedTest
    @CsvSource({"7,174", "6,87", "2,87", "1,0", "0,0", "-1,0"})
    void standardBoundaries(long days, long expected) {
        assertEquals(new Money(expected), new StandardRefundPolicy().calculateRefund(new Money(174), days));
    }

    @Test
    void roundsHalfCentUp() {
        Money payment = new Money(new BigDecimal("10.01"));
        Money refund = new StandardRefundPolicy().calculateRefund(payment, 2);
        assertEquals(new BigDecimal("5.01"), refund.amount());
    }

    @ParameterizedTest
    @ValueSource(longs = {7, 2, 1, 0, -1})
    void goldAlwaysReturnsFullPaymentForEligibleCancellations(long days) {
        assertEquals(new Money(174), new GoldRefundPolicy().calculateRefund(new Money(174), days));
    }
}
