package com.devtrack.enums;

public enum UserRole {
    ADMIN("Administrator"),
    MANAGER("Project Manager"),
    DEVELOPER("Software Developer");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
