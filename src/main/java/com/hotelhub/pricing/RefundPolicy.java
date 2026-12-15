package com.hotelhub.pricing;

import com.hotelhub.model.Money;

public interface RefundPolicy {
    Money calculateRefund(Money paidAmount, long daysRemaining);
}
