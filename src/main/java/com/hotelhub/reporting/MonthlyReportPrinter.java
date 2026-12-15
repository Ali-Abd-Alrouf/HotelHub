package com.hotelhub.reporting;

import java.io.PrintStream;

public final class MonthlyReportPrinter {
    private final MonthlyReportFormatter formatter;

    public MonthlyReportPrinter(MonthlyReportFormatter formatter) {
        this.formatter = formatter;
    }

    public void print(MonthlyReport report, PrintStream output) {
        output.print(formatter.format(report));
    }
}
