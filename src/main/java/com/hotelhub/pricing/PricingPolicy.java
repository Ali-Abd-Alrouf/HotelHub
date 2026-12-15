package com.hotelhub.pricing;

import java.math.BigDecimal;
import com.hotelhub.booking.DateRange;
import com.hotelhub.model.MembershipLevel;

public interface PricingPolicy {
    BigDecimal apply(BigDecimal subtotal, DateRange dates, MembershipLevel membership);
}
