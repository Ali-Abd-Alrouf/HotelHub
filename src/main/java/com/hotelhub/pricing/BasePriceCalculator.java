package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.model.Room;

public final class BasePriceCalculator implements PriceCalculator {
    private final Room room;

    public BasePriceCalculator(Room room) {
        this.room = room;
    }

    @Override
    public BigDecimal calculate(long nights) {
        return room.calculatePrice(nights).amount();
    }
}
