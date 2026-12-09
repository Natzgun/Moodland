package com.moodland.infrastructure.http;

/** A public API could not be reached or answered with an error. */
public final class ApiException extends RuntimeException {

    private final int status;

    public ApiException(String message, int status, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
