package com.hotelhub.payment;

import com.hotelhub.model.Money;
import com.thirdparty.PayFastClient;

import java.util.Optional;

public final class PayFastAdapter implements PaymentGateway {
    private final PayFastClient client;
    private final String merchantKey;

    public PayFastAdapter(PayFastClient client, String merchantKey) {
        this.client = client;
        this.merchantKey = merchantKey;
    }

    @Override
    public PaymentReceipt pay(Money amount, String reference) {
        int result = client.makeTxn(merchantKey, cents(amount), "USD");
        if (result != 0) {
            throw new PaymentException("PayFast declined payment: " + reason(result));
        }
        return new PaymentReceipt(this, reference, amount, Optional.empty());
    }

    @Override
    public void refund(PaymentReceipt receipt, Money amount) {
        receipt.validateRefund(this, amount);
        int result = client.reverseTxn(merchantKey, cents(amount));
        if (result != 0) {
            throw new RefundException("PayFast rejected refund: " + reason(result));
        }
    }

    private long cents(Money amount) {
        try {
            return amount.amount().movePointRight(2).longValueExact();
        } catch (ArithmeticException e) {
            throw new PaymentException("Amount cannot be represented in cents");
        }
    }

    private String reason(int result) {
        if (result == 402) {
            return "invalid amount";
        }
        if (result == 451) {
            return "transaction limit exceeded";
        }
        return "transaction unsuccessful";
    }
}
