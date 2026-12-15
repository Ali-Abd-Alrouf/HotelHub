package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.booking.DateRange;
import com.hotelhub.model.MembershipLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static com.hotelhub.model.MembershipLevel.GOLD;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PricingPolicyTest {
    @ParameterizedTest
    @CsvSource({
            "2026-06-30, 6, REGULAR, 100",
            "2026-07-01, 6, REGULAR, 120",
            "2026-08-31, 6, REGULAR, 120",
            "2026-09-01, 6, REGULAR, 100",
            "2026-09-01, 7, REGULAR, 90",
            "2026-03-10, 3, SILVER, 95",
            "2026-03-10, 3, GOLD, 90",
            "2026-07-01, 8, GOLD, 97.20",
            "2026-07-01, 8, SILVER, 102.60"
    })
    void standardAdjustments(LocalDate start, int nights, MembershipLevel membership, BigDecimal expected) {
        DateRange dates = new DateRange(start, start.plusDays(nights));
        BigDecimal result = new StandardPricingPolicy().apply(new BigDecimal("100"), dates, membership);
        assertEquals(0, expected.compareTo(result));
    }

    @Test
    void ramadanReplacesSummerLongStayAndGold() {
        LocalDate july = LocalDate.of(2026, 7, 1);
        DateRange dates = new DateRange(july, july.plusDays(8));
        BigDecimal result = new RamadanOfferPolicy().apply(new BigDecimal("1510"), dates, GOLD);
        assertEquals(new BigDecimal("1283.50"), result);
    }

    @Test
    void keepsEveryFractionAcrossStandardAdjustments() {
        LocalDate july = LocalDate.of(2026, 7, 1);
        DateRange dates = new DateRange(july, july.plusDays(8));
        BigDecimal result = new StandardPricingPolicy().apply(new BigDecimal("10.01"), dates, GOLD);
        assertEquals(0, new BigDecimal("9.72972").compareTo(result));
    }
}
