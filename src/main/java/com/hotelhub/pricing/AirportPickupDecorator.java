package com.hotelhub.pricing;

import java.math.BigDecimal;

public final class AirportPickupDecorator extends ExtraDecorator {
    private static final BigDecimal FEE = new BigDecimal("20.00");

    public AirportPickupDecorator(PriceCalculator wrapped) {
        super(wrapped);
    }

    @Override
    protected BigDecimal charge(long nights) {
        return FEE;
    }
}
