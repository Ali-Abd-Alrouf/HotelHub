package com.hotelhub.pricing;

import java.math.BigDecimal;

public abstract class ExtraDecorator implements PriceCalculator {
    private final PriceCalculator wrapped;

    protected ExtraDecorator(PriceCalculator wrapped) {
        this.wrapped = wrapped;
    }

    @Override
    public final BigDecimal calculate(long nights) {
        return wrapped.calculate(nights).add(charge(nights));
    }

    protected abstract BigDecimal charge(long nights);
}
