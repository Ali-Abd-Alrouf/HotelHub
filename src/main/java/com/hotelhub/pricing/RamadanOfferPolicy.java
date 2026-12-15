package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.booking.DateRange;
import com.hotelhub.model.MembershipLevel;

public final class RamadanOfferPolicy implements PricingPolicy {
    private static final BigDecimal RAMADAN_OFFER = new BigDecimal("0.85");

    @Override
    public BigDecimal apply(BigDecimal subtotal, DateRange dates, MembershipLevel membership) {
        return subtotal.multiply(RAMADAN_OFFER);
    }
}
