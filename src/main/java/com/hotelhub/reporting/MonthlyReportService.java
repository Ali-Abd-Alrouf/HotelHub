package com.hotelhub.reporting;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.DateRange;
import com.hotelhub.model.Money;
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.RoomRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.Set;

public final class MonthlyReportService {
    private record RoomNight(int roomNumber, LocalDate date) {}

    private final BookingRepository bookings;
    private final RoomRepository rooms;

    public MonthlyReportService(BookingRepository bookings, RoomRepository rooms) {
        this.bookings = bookings;
        this.rooms = rooms;
    }

    public MonthlyReport generate(YearMonth month) {
        if (month == null) {
            throw new IllegalArgumentException("Report month is required");
        }
        int totalRooms = rooms.findAll().size();
        int days = month.lengthOfMonth();
        Set<RoomNight> nights = new HashSet<>();
        BigDecimal revenue = BigDecimal.ZERO;

        for (Booking booking : bookings.findAll()) {
            DateRange dates = booking.getDates();
            if (booking.countsForOccupancy()) {
                addRoomNights(nights, booking.getRoom().getNumber(), dates, month);
            }

            // Both the stored price and any successful refund belong to the arrival month.
            if (month.equals(YearMonth.from(dates.getCheckIn()))) {
                if (booking.countsForRevenue()) {
                    revenue = revenue.add(booking.getTotal().amount());
                }
                revenue = revenue.subtract(booking.getRefundedAmount().amount());
            }
        }

        long capacity = (long) totalRooms * days;
        BigDecimal occupancy = capacity == 0 ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(nights.size()).movePointRight(2)
                        .divide(BigDecimal.valueOf(capacity), 2, RoundingMode.HALF_UP);
        return new MonthlyReport(month, totalRooms, days, nights.size(), occupancy, new Money(revenue));
    }

    private void addRoomNights(Set<RoomNight> nights, int number, DateRange dates, YearMonth month) {
        LocalDate first = month.atDay(1);
        LocalDate last = month.atEndOfMonth();
        LocalDate start = dates.getCheckIn().isAfter(first) ? dates.getCheckIn() : first;
        for (LocalDate day = start; !day.isAfter(last) && day.isBefore(dates.getCheckOut()); day = day.plusDays(1)) {
            nights.add(new RoomNight(number, day));
        }
    }
}
