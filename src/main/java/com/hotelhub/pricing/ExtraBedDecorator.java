package com.hotelhub.pricing;

import java.math.BigDecimal;

public final class ExtraBedDecorator extends ExtraDecorator {
    private static final BigDecimal NIGHTLY_RATE = new BigDecimal("15.00");

    public ExtraBedDecorator(PriceCalculator wrapped) {
        super(wrapped);
    }

    @Override
    protected BigDecimal charge(long nights) {
        return NIGHTLY_RATE.multiply(BigDecimal.valueOf(nights));
    }
}
