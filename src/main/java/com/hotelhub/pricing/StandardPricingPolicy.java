package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.booking.DateRange;
import com.hotelhub.model.MembershipLevel;
import java.time.Month;
import java.util.Map;

public final class StandardPricingPolicy implements PricingPolicy {
    private static final BigDecimal SUMMER = new BigDecimal("1.20");
    private static final BigDecimal LONG_STAY = new BigDecimal("0.90");
    private static final int LONG_STAY_NIGHTS = 7;
    private static final Map<MembershipLevel, BigDecimal> MEMBERSHIP_FACTORS = Map.of(
            MembershipLevel.REGULAR, BigDecimal.ONE,
            MembershipLevel.SILVER, new BigDecimal("0.95"),
            MembershipLevel.GOLD, new BigDecimal("0.90")
    );

    @Override
    public BigDecimal apply(BigDecimal subtotal, DateRange dates, MembershipLevel membership) {
        BigDecimal amount = subtotal;
        Month month = dates.getCheckIn().getMonth();
        if (month == Month.JULY || month == Month.AUGUST) {
            amount = amount.multiply(SUMMER);
        }
        if (dates.getNights() >= LONG_STAY_NIGHTS) {
            amount = amount.multiply(LONG_STAY);
        }
        return amount.multiply(MEMBERSHIP_FACTORS.get(membership));
    }
}
