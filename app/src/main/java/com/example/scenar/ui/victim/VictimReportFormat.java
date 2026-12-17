package com.example.scenar.ui.victim;

import java.util.Locale;
import java.util.concurrent.CompletionException;

/** Pure formatting and validation helpers for the victim report flow. No Android dependencies. */
final class VictimReportFormat {
    static final int SUMMARY_LIMIT = 4000;
    static final String NOT_PROVIDED = "Not provided";

    private VictimReportFormat() {
    }

    static String valueOrEmpty(Object value) {
        return value == null ? "" : value.toString();
    }

    /** The value, or "Not provided" when it is missing or blank. */
    static String provided(Object value) {
        String text = valueOrEmpty(value);
        return text.isBlank() ? NOT_PROVIDED : text;
    }

    /** "lat, lng" with five decimals, or "" when either part is missing. */
    static String coordinates(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) return "";
        return String.format(Locale.ROOT, "%.5f, %.5f", latitude, longitude);
    }

    /** Captured device coordinates, with accuracy when the device reported it. */
    static String coordinates(VictimReportDraft.Coordinates point) {
        String position = coordinates(point.latitude(), point.longitude());
        return point.accuracyMeters() == null ? position
                : position + " · accuracy about " + Math.round(point.accuracyMeters()) + " m";
    }

    /** True when a generated report has a usable summary. */
    static boolean isUsable(VictimReportDraft.Report report) {
        return report != null
                && report.summary() != null
                && !report.summary().trim().isEmpty()
                && report.summary().length() <= SUMMARY_LIMIT;
    }

    /** User-facing message for a failed generation. Validation messages are passed through. */
    static String generationFailureMessage(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof IllegalArgumentException
                && cause.getMessage() != null
                && !cause.getMessage().isBlank()) {
            return cause.getMessage() + " Your entered details are still available.";
        }
        return "The report could not be generated. Your entered details are still available. Please try again.";
    }
}
