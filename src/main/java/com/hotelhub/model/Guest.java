package com.hotelhub.model;

public final class Guest {
    private final String name;
    private final Email email;
    private final String phone;
    private final MembershipLevel membership;

    public Guest(String name, Email email, String phone, MembershipLevel membership) {
        if (name == null || name.isBlank()) {
            throw new InvalidGuestException("Guest name is required");
        }
        if (email == null) {
            throw new InvalidGuestException("Guest email is required");
        }
        if (membership == null) {
            throw new InvalidGuestException("Guest membership level is required");
        }
        this.name = name;
        this.email = email;
        this.phone = phone == null || phone.isBlank() ? null : phone;
        this.membership = membership;
    }

    public String getName() {
        return name;
    }

    public Email getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public MembershipLevel getMembership() {
        return membership;
    }

    public boolean hasPhone() {
        return phone != null;
    }
}
