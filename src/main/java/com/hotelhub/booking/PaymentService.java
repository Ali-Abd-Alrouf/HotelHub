package com.hotelhub.booking;

import com.hotelhub.payment.PaymentException;
import com.hotelhub.payment.PaymentGateway;
import com.hotelhub.payment.PaymentReceipt;

import java.util.Map;

public final class PaymentService {
    private final Map<String, PaymentGateway> gateways;
    private PaymentGateway active;

    public PaymentService(Map<String, PaymentGateway> gateways, String initialGateway) {
        this.gateways = Map.copyOf(gateways);
        selectGateway(initialGateway);
    }

    public String activeGatewayName() {
        return gatewayName(active);
    }

    public String gatewayName(PaymentGateway gateway) {
        return gateways.entrySet().stream()
                .filter(entry -> entry.getValue() == gateway)
                .map(Map.Entry::getKey)
                .findFirst().orElseThrow(() -> new PaymentException("Unregistered payment gateway"));
    }

    public void selectGateway(String name) {
        PaymentGateway gateway = gateways.get(name);
        if (gateway == null) {
            throw new PaymentException("Unknown payment gateway: " + name);
        }
        active = gateway;
    }

    public PaymentReceipt pay(Booking booking) {
        String reference = "Booking-" + booking.getId();
        booking.pay(() -> active.pay(booking.getTotal(), reference));
        return booking.getPaymentReceipt().orElseThrow();
    }
}
