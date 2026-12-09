package com.devtrack.enums;

public enum TaskStatus {

    TODO("To Do"),
    IN_PROGRESS("Project Manager"),
    IN_REVIEW("Software Developer"),
    DONE("Done");

    private final String displayName;

    TaskStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
