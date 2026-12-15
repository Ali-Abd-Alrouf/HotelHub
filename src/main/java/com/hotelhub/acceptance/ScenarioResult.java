package com.hotelhub.acceptance;

import java.util.function.Supplier;

public record ScenarioResult(String id, String description, String expected, String actual, boolean unexpectedError) {
    static ScenarioResult evaluate(String id, String description, String expected, Supplier<String> workflow) {
        try {
            return new ScenarioResult(id, description, expected, workflow.get(), false);
        } catch (RuntimeException failure) {
            return new ScenarioResult(id, description, expected, "Unexpected " + failure, true);
        }
    }

    public boolean passed() {
        return !unexpectedError && expected.equals(actual);
    }
}
