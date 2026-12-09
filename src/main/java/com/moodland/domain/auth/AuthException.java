package com.moodland.domain.auth;

/** A login or registration attempt that was refused; the message is safe to show to the user. */
public final class AuthException extends RuntimeException {

    public AuthException(String message) {
        super(message);
    }
}
