package com.hotelhub.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Money(BigDecimal amount) {
    public Money {
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public Money(long units) {
        this(BigDecimal.valueOf(units));
    }

    public Money add(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money multiply(long nights) {
        if (nights <= 0) {
            throw new InvalidNightsException(nights);
        }
        return new Money(amount.multiply(BigDecimal.valueOf(nights)));
    }
}
