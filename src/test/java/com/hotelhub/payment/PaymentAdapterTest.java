package com.hotelhub.payment;

import com.hotelhub.model.Money;
import com.thirdparty.GlobalPayGateway;
import com.thirdparty.PayFastClient;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PaymentAdapterTest {
    private final PaymentGateway fast = new PayFastAdapter(new PayFastClient(), "demo");
    private final PaymentGateway global = new GlobalPayAdapter(new GlobalPayGateway(), "demo");

    @Test
    void payFastLimitAndReference() {
        PaymentReceipt receipt = fast.pay(new Money(5000), "booking");
        assertTrue(receipt.transactionId().isEmpty());
        assertEquals("booking", receipt.reference());
        var error = assertThrows(PaymentException.class,
                () -> fast.pay(new Money(new BigDecimal("5000.01")), "booking"));
        assertTrue(error.getMessage().contains("limit"));
        assertFalse(error.getMessage().contains("451"));
    }

    @Test
    void payFastInvalidAmountIsTranslated() {
        var error = assertThrows(PaymentException.class, () -> fast.pay(new Money(0), "booking"));
        assertTrue(error.getMessage().contains("invalid amount"));
        assertFalse(error.getMessage().contains("402"));
    }

    @Test
    void globalPayLimitAndTransactionId() {
        PaymentReceipt receipt = global.pay(new Money(3000), "booking");
        assertTrue(receipt.transactionId().orElseThrow().startsWith("GP-"));
        var error = assertThrows(PaymentException.class,
                () -> global.pay(new Money(new BigDecimal("3000.01")), "booking"));
        assertEquals("Payment declined: transaction limit exceeded", error.getMessage());
    }

    @Test
    void globalPayInvalidAmountIsTranslated() {
        var error = assertThrows(PaymentException.class, () -> global.pay(new Money(0), "booking"));
        assertEquals("Payment declined: invalid amount", error.getMessage());
    }

    @Test
    void globalPayUnknownErrorHidesInternalDetails() {
        GlobalPayGateway failing = new GlobalPayGateway() {
            @Override
            public String charge(String token, BigDecimal amount, String currency, String reference)
                    throws GlobalPayException {
                throw new GlobalPayException("Internal gateway failure #987");
            }
        };
        PaymentGateway gateway = new GlobalPayAdapter(failing, "demo");
        var error = assertThrows(PaymentException.class, () -> gateway.pay(new Money(100), "booking"));
        assertEquals("Payment could not be processed", error.getMessage());
    }

    @Test
    void rejectsMismatchedProviderAndExcessiveOrNonPositiveRefund() {
        PaymentReceipt receipt = fast.pay(new Money(100), "booking");
        assertThrows(RefundException.class, () -> global.refund(receipt, new Money(100)));
        assertThrows(RefundException.class, () -> fast.refund(receipt, new Money(101)));
        assertThrows(RefundException.class, () -> fast.refund(receipt, new Money(0)));
    }

    @Test
    void globalPayRefundFailureIsTranslated() {
        GlobalPayGateway declining = new GlobalPayGateway() {
            @Override
            public void refund(String token, String id, BigDecimal amount) throws GlobalPayException {
                throw new GlobalPayException("Refund rejected");
            }
        };
        PaymentGateway gateway = new GlobalPayAdapter(declining, "demo");
        PaymentReceipt receipt = gateway.pay(new Money(100), "booking");
        var error = assertThrows(RefundException.class, () -> gateway.refund(receipt, new Money(100)));
        assertEquals("Refund could not be processed", error.getMessage());
    }
}
