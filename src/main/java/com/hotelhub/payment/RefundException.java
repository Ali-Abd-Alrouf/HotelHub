package com.hotelhub.payment;

public class RefundException extends PaymentException {
    public RefundException(String message) {
        super(message);
    }
}
