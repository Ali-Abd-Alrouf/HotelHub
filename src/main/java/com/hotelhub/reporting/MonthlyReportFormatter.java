package com.hotelhub.reporting;

import java.util.Locale;

public final class MonthlyReportFormatter {
    public String format(MonthlyReport report) {
        return String.format(Locale.ROOT, """
                ================================
                MONTHLY HOTEL REPORT
                Month: %s
                Total rooms: %d
                Days in month: %d
                Booked room-nights: %d
                Occupancy rate: %.2f%%
                Revenue: %.2f USD
                ================================
                """, report.month(), report.totalRooms(), report.daysInMonth(), report.bookedRoomNights(),
                report.occupancyPercentage(), report.revenue().amount());
    }
}
