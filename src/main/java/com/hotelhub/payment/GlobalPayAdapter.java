package com.hotelhub.payment;

import com.hotelhub.model.Money;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.GlobalPayGateway.GlobalPayException;

import java.util.Optional;

public final class GlobalPayAdapter implements PaymentGateway {
    private final GlobalPayGateway client;
    private final String apiToken;

    public GlobalPayAdapter(GlobalPayGateway client, String apiToken) {
        this.client = client;
        this.apiToken = apiToken;
    }

    @Override
    public PaymentReceipt pay(Money amount, String reference) {
        try {
            String id = client.charge(apiToken, amount.amount(), "USD", reference);
            return new PaymentReceipt(this, reference, amount, Optional.of(id));
        } catch (GlobalPayException e) {
            throw new PaymentException(paymentMessage(e.getMessage()));
        }
    }

    private static String paymentMessage(String message) {
        if ("DECLINED: over limit".equals(message)) {
            return "Payment declined: transaction limit exceeded";
        }
        if ("DECLINED: invalid amount".equals(message)) {
            return "Payment declined: invalid amount";
        }
        return "Payment could not be processed";
    }

    @Override
    public void refund(PaymentReceipt receipt, Money amount) {
        receipt.validateRefund(this, amount);
        String id = receipt.transactionId()
                .orElseThrow(() -> new RefundException("Missing GlobalPay transaction ID"));
        try {
            client.refund(apiToken, id, amount.amount());
        } catch (GlobalPayException e) {
            throw new RefundException("Refund could not be processed");
        }
    }
}
