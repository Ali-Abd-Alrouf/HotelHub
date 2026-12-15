package com.hotelhub.ui;

import com.hotelhub.booking.PaymentService;
import com.hotelhub.events.AuditLog;
import com.hotelhub.pricing.PricingPolicy;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.reporting.MonthlyReportExporter;
import com.hotelhub.reporting.MonthlyReportPrinter;
import com.hotelhub.reporting.MonthlyReportService;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class ManagerMenu {
    private final ConsoleInput input;
    private final PrintStream out;
    private final PricingService pricing;
    private final Map<String, PricingPolicy> policies;
    private final PaymentService payments;
    private final AuditLog audit;
    private final MonthlyReportService reports;
    private final MonthlyReportPrinter printer;
    private final MonthlyReportExporter exporter;
    private final Path directory;

    ManagerMenu(ConsoleInput input, PrintStream out, PricingService pricing, Map<String, PricingPolicy> policies,
                PaymentService payments, AuditLog audit, MonthlyReportService reports,
                MonthlyReportPrinter printer, MonthlyReportExporter exporter, Path directory) {
        this.input = input;
        this.out = out;
        this.pricing = pricing;
        this.policies = policies;
        this.payments = payments;
        this.audit = audit;
        this.reports = reports;
        this.printer = printer;
        this.exporter = exporter;
        this.directory = directory;
    }

    void run() {
        input.menu("MANAGER", List.of("View current configuration", "Change pricing policy",
                "Change payment provider", "Generate monthly report", "View audit log"), "Back", this::handle);
    }

    private void handle(int option) {
        switch (option) {
            case 1 -> configuration();
            case 2 -> {
                String name = input.choose("Pricing policy", List.copyOf(policies.keySet()));
                pricing.setPolicy(policies.get(name));
                configuration();
            }
            case 3 -> {
                payments.selectGateway(input.choose("Payment provider", payments.gatewayNames()));
                configuration();
            }
            case 4 -> report();
            case 5 -> viewAudit();
        }
    }

    private void configuration() {
        String name = policies.entrySet().stream()
                .filter(entry -> entry.getValue() == pricing.activePolicy())
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        out.println("Pricing policy: " + name);
        out.println("Payment provider: " + payments.activeGatewayName());
    }

    private void report() {
        var report = reports.generate(input.month());
        printer.print(report, out);
        if (input.yes("Export to a text file")) {
            Path file = directory.resolve("report-" + report.month() + ".txt").toAbsolutePath().normalize();
            try {
                exporter.export(report, file);
                out.println("Report saved to " + file);
            } catch (IOException | SecurityException e) {
                out.println("Could not export report: " + e.getMessage());
            }
        }
    }

    private void viewAudit() {
        var lifecycle = audit.lifecycleEntries();
        var commands = audit.commandEntries();
        if (lifecycle.isEmpty() && commands.isEmpty()) {
            out.println("Audit log is empty.");
            return;
        }
        out.println("Booking lifecycle");
        for (var entry : lifecycle) {
            out.printf(Locale.ROOT, "%s | Booking #%d | Room %d | %s | %s -> %s%n",
                    entry.timestamp(), entry.bookingId(), entry.roomNumber(), entry.action(),
                    entry.previousState() == null ? "-" : entry.previousState(), entry.newState());
        }
        out.println("Command history");
        for (var entry : commands) {
            String target = entry.bookingId() == null ? "-" : "Booking #" + entry.bookingId();
            out.printf(Locale.ROOT, "%s | %s | %s | %s | %s%s%n", entry.timestamp(), target,
                    entry.action(), entry.commandName(), entry.successful() ? "" : "Failed: ", entry.outcome());
        }
    }
}
