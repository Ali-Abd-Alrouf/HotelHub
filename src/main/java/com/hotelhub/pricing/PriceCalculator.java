package com.hotelhub.pricing;

import java.math.BigDecimal;

public interface PriceCalculator {
    BigDecimal calculate(long nights);
}
