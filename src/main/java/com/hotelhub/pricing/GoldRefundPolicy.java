package com.hotelhub.pricing;

import com.hotelhub.model.Money;

public final class GoldRefundPolicy implements RefundPolicy {
    @Override
    public Money calculateRefund(Money paidAmount, long daysRemaining) {
        return paidAmount;
    }
}
