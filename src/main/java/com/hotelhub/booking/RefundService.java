package com.hotelhub.booking;

import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.payment.PaymentReceipt;
import com.hotelhub.payment.RefundException;
import com.hotelhub.pricing.RefundPolicy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

public final class RefundService {
    private final Clock clock;
    private final Map<MembershipLevel, RefundPolicy> policies;

    public RefundService(Clock clock, Map<MembershipLevel, RefundPolicy> policies) {
        this.clock = clock;
        this.policies = Map.copyOf(policies);
    }

    public UUID cancel(Booking booking) {
        return booking.cancel(() -> processRefund(booking));
    }

    private Money processRefund(Booking booking) {
        PaymentReceipt receipt = booking.getPaymentReceipt()
                .orElseThrow(() -> new RefundException("Missing original payment receipt"));
        RefundPolicy policy = policies.get(booking.getGuest().getMembership());
        if (policy == null) {
            throw new RefundException("Missing refund policy for guest membership");
        }
        long daysRemaining = ChronoUnit.DAYS.between(LocalDate.now(clock), booking.getDates().getCheckIn());
        Money amount = policy.calculateRefund(receipt.paidAmount(), daysRemaining);
        if (amount.amount().signum() < 0 || amount.amount().compareTo(receipt.paidAmount().amount()) > 0) {
            throw new RefundException("Calculated refund outside the original payment range");
        }
        if (amount.amount().signum() > 0) {
            receipt.gateway().refund(receipt, amount);
        }
        return amount;
    }
}
