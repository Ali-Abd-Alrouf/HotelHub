package com.hotelhub.payment;

import com.hotelhub.model.Money;

import java.util.Objects;
import java.util.Optional;

public record PaymentReceipt(PaymentGateway gateway, String reference, Money paidAmount,
                             Optional<String> transactionId) {
    public PaymentReceipt {
        Objects.requireNonNull(gateway);
        Objects.requireNonNull(reference);
        Objects.requireNonNull(transactionId);
        if (paidAmount.amount().signum() <= 0) {
            throw new PaymentException("Paid amount must be positive");
        }
    }

    void validateRefund(PaymentGateway provider, Money amount) {
        if (gateway != provider) {
            throw new RefundException("Refund must use the original gateway");
        }
        if (amount.amount().signum() <= 0 || amount.amount().compareTo(paidAmount.amount()) > 0) {
            throw new RefundException("Refund must be positive and cannot exceed the payment");
        }
    }
}
