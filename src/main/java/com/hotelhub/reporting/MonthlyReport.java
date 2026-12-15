package com.hotelhub.reporting;

import com.hotelhub.model.Money;

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthlyReport(YearMonth month, int totalRooms, int daysInMonth, long bookedRoomNights,
                            BigDecimal occupancyPercentage, Money revenue) {
}
