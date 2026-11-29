package com.otoviser.backend.report.model;

public enum ReportStatus {
    OPEN,
    /** A platform admin acted on it (for example hid the review or suspended the business). */
    RESOLVED,
    /** Looked at, nothing wrong found. */
    DISMISSED
}
