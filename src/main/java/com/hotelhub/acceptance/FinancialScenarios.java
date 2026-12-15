package com.hotelhub.acceptance;

import com.hotelhub.booking.Booking;
import com.hotelhub.payment.PaymentException;
import com.hotelhub.ui.Main;

import java.util.List;

import static com.hotelhub.acceptance.ScenarioFixture.*;
import static com.hotelhub.acceptance.ScenarioResult.evaluate;
import static com.hotelhub.booking.Extra.EXTRA_BED;
import static com.hotelhub.model.MembershipLevel.REGULAR;
import static com.hotelhub.model.MembershipLevel.SILVER;

final class FinancialScenarios {
    private ScenarioFixture silver;
    private Booking original;
    private ScenarioFixture retry;
    private Booking suite;

    List<ScenarioResult> pricing() {
        return List.of(
                evaluate("P1", "Standard single", "174.00 USD",
                        () -> usd(new ScenarioFixture(date(3, 10)).p1().getTotal())),
                evaluate("P2", "Silver double with bed", "231.42 USD", () -> {
                    silver = new ScenarioFixture(date(11, 5));
                    original = silver.book(guest(SILVER, null), 201, date(11, 5), date(11, 7), EXTRA_BED);
                    return usd(original.getTotal());
                }),
                evaluate("P3", "Gold summer suite", "1702.56 USD",
                        () -> usd(new ScenarioFixture(date(7, 1)).p3().getTotal())),
                evaluate("P4", "Ramadan double", "266.22 USD", () -> {
                    var fixture = new ScenarioFixture(date(2, 15));
                    fixture.pricing.setPolicy(Main.RAMADAN_OFFER);
                    return usd(fixture.book(guest(REGULAR, null), 201, date(2, 15), date(2, 18)).getTotal());
                }),
                evaluate("P5", "P2 after policy change", "231.42 USD", () -> {
                    silver.pricing.setPolicy(Main.RAMADAN_OFFER);
                    return usd(silver.service.findBooking(original.getId()).getTotal());
                })
        );
    }

    List<ScenarioResult> payments() {
        return List.of(
                evaluate("Y1", "PayFast payment", "PayFast 174.00 USD, CONFIRMED", () -> {
                    var fixture = new ScenarioFixture(date(3, 10));
                    return pay(fixture, fixture.p1());
                }),
                evaluate("Y2", "GlobalPay limit",
                        "3784.50 USD, GlobalPay payment failed: DECLINED: over limit, PENDING", this::decline),
                evaluate("Y3", "Retry Y2", "PayFast 3784.50 USD, CONFIRMED", () -> {
                    retry.service.selectGateway("PayFast");
                    return pay(retry, suite);
                })
        );
    }

    private String pay(ScenarioFixture fixture, Booking booking) {
        var receipt = fixture.service.pay(booking.getId());
        if (booking.getPaymentReceipt().orElseThrow() != receipt) {
            return "Payment receipt was not retained";
        }
        return fixture.payments.gatewayName(receipt.gateway()) + " " + usd(receipt.paidAmount())
                + ", " + booking.getStatus();
    }

    private String decline() {
        retry = new ScenarioFixture(date(11, 1));
        suite = retry.book(guest(REGULAR, null), 301, date(11, 1), date(11, 21));
        retry.service.selectGateway("GlobalPay");
        try {
            return pay(retry, suite);
        } catch (PaymentException declined) {
            return usd(suite.getTotal()) + ", " + declined.getMessage() + ", " + suite.getStatus()
                    + (suite.getPaymentReceipt().isPresent() ? ", unexpected receipt" : "");
        }
    }

    List<ScenarioResult> refunds() {
        return List.of(
                evaluate("R1", "Nine days before", "174.00 USD, CANCELLED", () -> refundP1(1)),
                evaluate("R2", "Four days before", "87.00 USD, CANCELLED", () -> refundP1(6)),
                evaluate("R3", "One day before", "0.00 USD, CANCELLED", () -> refundP1(9)),
                evaluate("R4", "Gold one day before", "1702.56 USD, CANCELLED", () -> {
                    var fixture = new ScenarioFixture(date(6, 30));
                    return paidCancellation(fixture, fixture.p3());
                }),
                evaluate("R5", "Unpaid cancellation", "PENDING -> CANCELLED, paid=false, refund=0.00 USD", () -> {
                    var fixture = new ScenarioFixture(date(3, 1));
                    Booking booking = fixture.p1();
                    String before = booking.getStatus();
                    fixture.cancel(booking);
                    return before + " -> " + booking.getStatus() + ", paid=" + booking.getPaymentReceipt().isPresent()
                            + ", refund=" + usd(booking.getRefundedAmount());
                })
        );
    }

    private String refundP1(int day) {
        var fixture = new ScenarioFixture(date(3, day));
        return paidCancellation(fixture, fixture.p1());
    }

    private String paidCancellation(ScenarioFixture fixture, Booking booking) {
        fixture.service.pay(booking.getId());
        fixture.cancel(booking);
        return usd(booking.getRefundedAmount()) + ", " + booking.getStatus();
    }
}
