package com.hotelhub.pricing;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

import com.hotelhub.booking.DateRange;
import com.hotelhub.booking.Extra;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.model.Room;

public final class PricingService {
    private static final BigDecimal VAT_FACTOR = new BigDecimal("1.16");
    private final Map<Extra, UnaryOperator<PriceCalculator>> decorators;
    private PricingPolicy activePolicy;

    public PricingService(PricingPolicy initialPolicy, Map<Extra, UnaryOperator<PriceCalculator>> decorators) {
        this.decorators = Map.copyOf(decorators);
        setPolicy(initialPolicy);
    }

    public PricingPolicy activePolicy() {
        return activePolicy;
    }

    public void setPolicy(PricingPolicy policy) {
        activePolicy = Objects.requireNonNull(policy, "Pricing policy is required");
    }

    public Money calculateTotal(Room room, DateRange dates, MembershipLevel membership, Set<Extra> extras) {
        PriceCalculator calculator = new BasePriceCalculator(room);
        for (Extra extra : extras) {
            var factory = decorators.get(extra);
            if (factory == null) {
                throw new IllegalStateException("No price decorator registered for " + extra);
            }
            calculator = factory.apply(calculator);
        }
        BigDecimal subtotal = calculator.calculate(dates.getNights());
        BigDecimal adjusted = activePolicy.apply(subtotal, dates, membership);
        // Money applies HALF_UP to two decimal places after VAT.
        return new Money(adjusted.multiply(VAT_FACTOR));
    }
}
