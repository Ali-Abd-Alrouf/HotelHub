package com.hotelhub.pricing;

import com.hotelhub.model.Money;

import java.math.BigDecimal;

public final class StandardRefundPolicy implements RefundPolicy {
    private static final int FULL_REFUND_DAYS = 7;
    private static final int PARTIAL_REFUND_DAYS = 2;
    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final Money NO_REFUND = new Money(BigDecimal.ZERO);

    @Override
    public Money calculateRefund(Money paidAmount, long daysRemaining) {
        if (daysRemaining >= FULL_REFUND_DAYS) {
            return paidAmount;
        }
        if (daysRemaining >= PARTIAL_REFUND_DAYS) {
            return new Money(paidAmount.amount().multiply(HALF));
        }
        return NO_REFUND;
    }
}
