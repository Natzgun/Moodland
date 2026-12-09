package com.moodland.infrastructure.launcher;

/** Export to the launcher could not be completed; the message is meant for the user. */
public final class InstallException extends RuntimeException {

    public InstallException(String message) {
        super(message);
    }

    public InstallException(String message, Throwable cause) {
        super(message, cause);
    }
}
