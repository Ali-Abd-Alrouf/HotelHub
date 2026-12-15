package com.hotelhub.booking;

import com.hotelhub.model.Guest;
import com.hotelhub.model.Money;
import com.hotelhub.model.Room;
import com.hotelhub.payment.PaymentReceipt;
import com.hotelhub.pricing.PricingService;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

public final class Booking {
    private final long id;
    private final Guest guest;
    private final Room room;
    private final DateRange dates;
    private final Set<Extra> extras;
    private final String specialRequests;
    private final Money total;
    private BookingState state = new PendingState();
    private PaymentReceipt receipt;
    private Money refundedAmount = new Money(0);

    Booking(long id, Guest guest, Room room, DateRange dates, Set<Extra> extras,
            String specialRequests, PricingService pricing) {
        if (id <= 0) {
            throw new InvalidBookingException("Booking ID must be positive");
        }
        if (guest == null) {
            throw new InvalidBookingException("A guest is required");
        }
        if (room == null) {
            throw new InvalidBookingException("A room is required");
        }
        if (dates == null) {
            throw new InvalidBookingException("Booking dates are required");
        }
        if (!room.isBookable()) {
            throw new RoomNotAvailableException(room.getNumber(), "under maintenance");
        }
        this.id = id;
        this.guest = guest;
        this.room = room;
        this.dates = dates;
        this.extras = Set.copyOf(extras);
        this.specialRequests = specialRequests;
        this.total = pricing.calculateTotal(room, dates, guest.getMembership(), this.extras);
    }

    public String getStatus() {
        return state.status();
    }

    public boolean blocksAvailability() {
        return state.blocksAvailability();
    }

    public boolean countsForOccupancy() {
        return state.countsForOccupancy();
    }

    public boolean countsForRevenue() {
        return state.countsForRevenue();
    }

    // Only the eligible state invokes the financial operation.
    void pay(Supplier<PaymentReceipt> charge) {
        state = state.pay(() -> {
            PaymentReceipt payment = charge.get();
            if (payment == null) {
                return false;
            }
            receipt = payment;
            return true;
        });
    }

    public Optional<PaymentReceipt> getPaymentReceipt() {
        return Optional.ofNullable(receipt);
    }

    UUID cancel(Supplier<Money> refund) {
        state = state.cancel(refund == null ? null : () -> {
            Money amount = refund.get();
            if (amount == null) {
                return false;
            }
            refundedAmount = amount;
            return true;
        });
        return state.id;
    }

    public Money getRefundedAmount() {
        return refundedAmount;
    }

    public boolean hasPositiveRefund() {
        return refundedAmount.amount().signum() > 0;
    }

    public UUID checkIn(LocalDate today) {
        state = state.checkIn(room, dates.getCheckIn(), today);
        return state.id;
    }

    public UUID checkOut() {
        state = state.checkOut(room);
        return state.id;
    }

    public void requireCurrentState(UUID expected) {
        if (!state.id.equals(expected)) {
            throw new InvalidBookingException("Booking " + id + " has changed since the command");
        }
    }

    public void requireRemovable() {
        state.requireRemovable();
    }

    public void undoCheckIn(UUID expected) {
        requireCurrentState(expected);
        state = state.undoCheckIn(room);
    }

    public void validateCheckoutUndo(UUID expected) {
        requireCurrentState(expected);
        state.validateCheckoutUndo(room);
    }

    public void undoCheckOut(UUID expected) {
        validateCheckoutUndo(expected);
        state = state.undoCheckOut(room);
    }

    public void validateCancellationUndo(UUID expected) {
        requireCurrentState(expected);
        if (hasPositiveRefund()) {
            throw new InvalidBookingException("Cannot undo cancellation because a refund has already been issued");
        }
    }

    public UUID undoCancellation(UUID expected) {
        validateCancellationUndo(expected);
        state = state.undoCancellation();
        return state.id;
    }

    public void markNoShow(LocalDate today) {
        state = state.markNoShow(dates.getCheckIn(), today);
    }

    public Money getTotal() {
        return total;
    }

    public long getId() {
        return id;
    }

    public Guest getGuest() {
        return guest;
    }

    public Room getRoom() {
        return room;
    }

    public DateRange getDates() {
        return dates;
    }

    public Set<Extra> getExtras() {
        return extras;
    }

    public String getSpecialRequests() {
        return specialRequests;
    }
}
