package com.hotelhub.acceptance;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

public final class AcceptanceScenarioRunner {
    private static final String LINE = "========================================";
    private static final Map<String, String> GROUPS = Map.of(
            "P", "Pricing", "Y", "Payments", "R", "Refunds", "L", "Lifecycle", "U", "Undo and Redo");

    public List<ScenarioResult> run() {
        var finance = new FinancialScenarios();
        var lifecycle = new LifecycleScenarios();
        List<ScenarioResult> results = new ArrayList<>();
        results.addAll(finance.pricing());
        results.addAll(finance.payments());
        results.addAll(finance.refunds());
        results.addAll(lifecycle.lifecycle());
        results.addAll(lifecycle.undoRedo());
        return List.copyOf(results);
    }

    public void runAndPrint(PrintStream out) {
        out.println();
        out.println(LINE);
        out.println("HOTELHUB ACCEPTANCE SCENARIOS");
        out.println(LINE);
        out.println("Payment SDK activity");
        printResults(run(), out);
    }

    void printResults(List<ScenarioResult> results, PrintStream out) {
        for (var result : results) {
            out.printf(Locale.ROOT, "%n[%s] %s%nExpected: %s%nActual:   %s%nResult:   %s%n",
                    result.id(), result.description(), result.expected(), result.actual(),
                    result.passed() ? "PASS" : "FAIL");
        }

        out.println();
        out.println(LINE);
        out.println("ACCEPTANCE TEST SUMMARY");
        out.println(LINE);
        var groups = results.stream().collect(Collectors.groupingBy(
                result -> result.id().substring(0, 1), LinkedHashMap::new, Collectors.toList()));
        groups.forEach((prefix, group) -> {
            long passed = group.stream().filter(ScenarioResult::passed).count();
            out.printf(Locale.ROOT, "%-18s %d/%d%n", GROUPS.getOrDefault(prefix, prefix) + ":", passed, group.size());
        });
        var failed = results.stream().filter(result -> !result.passed()).map(ScenarioResult::id).toList();
        out.println("----------------------------------------");
        out.printf(Locale.ROOT, "%-18s %d/%d%n", "Total:", results.size() - failed.size(), results.size());
        out.printf(Locale.ROOT, "%-18s %d%n", "Failed:", failed.size());
        if (!failed.isEmpty()) {
            out.println("Failed IDs: " + String.join(", ", failed));
        }
        out.println(LINE);
    }
}
