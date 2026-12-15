package com.hotelhub.reporting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MonthlyReportExporter {
    private final MonthlyReportFormatter formatter;

    public MonthlyReportExporter(MonthlyReportFormatter formatter) {
        this.formatter = formatter;
    }

    public void export(MonthlyReport report, Path destination) throws IOException {
        Files.writeString(destination, formatter.format(report), StandardCharsets.UTF_8);
    }
}
