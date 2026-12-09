package com.moodland.domain.model;

/** A compatibility finding about a selection of content. */
public record Issue(Severity severity, String subject, String message) {

    public static Issue error(String subject, String message) {
        return new Issue(Severity.ERROR, subject, message);
    }

    public static Issue warning(String subject, String message) {
        return new Issue(Severity.WARNING, subject, message);
    }

    public static Issue info(String subject, String message) {
        return new Issue(Severity.INFO, subject, message);
    }
}
