package com.moodland.domain.auth;

public interface PasswordHasher {

    String hash(char[] password);

    boolean verify(char[] password, String storedHash);
}
