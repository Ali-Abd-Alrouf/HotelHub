package com.hotelhub.payment;

import com.hotelhub.model.Money;

public interface PaymentGateway {
    PaymentReceipt pay(Money amount, String reference);
    void refund(PaymentReceipt receipt, Money amount);
}
