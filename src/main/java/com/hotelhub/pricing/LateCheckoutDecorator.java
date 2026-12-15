package com.hotelhub.pricing;

import java.math.BigDecimal;

public final class LateCheckoutDecorator extends ExtraDecorator {
    private static final BigDecimal FEE = new BigDecimal("25.00");

    public LateCheckoutDecorator(PriceCalculator wrapped) {
        super(wrapped);
    }

    @Override
    protected BigDecimal charge(long nights) {
        return FEE;
    }
}
