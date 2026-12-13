package com.hotelhub.model;

import java.util.regex.Pattern;

public record Email(String value) {
    private static final String ATOM = "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final String LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?";
    private static final Pattern ADDRESS = Pattern.compile(
            ATOM + "(?:\\." + ATOM + ")*@" + LABEL + "(?:\\." + LABEL + ")+");

    public Email {
        if (value == null || value.isBlank()) {
            throw new InvalidEmailException("Email is required");
        }
        if (value.length() > 254 || value.indexOf('@') > 64 || !ADDRESS.matcher(value).matches()) {
            throw new InvalidEmailException("Expected an email address such as name@example.com");
        }
    }
}
