package com.moodland.domain.auth;

import java.time.Instant;

/** A local Moodland account. The password is only ever stored as a salted hash. */
public record Account(
        String username,
        String minecraftName,
        String passwordHash,
        Instant createdAt,
        int failedAttempts,
        Instant lockedUntil) {

    public Account {
        minecraftName = minecraftName == null ? "" : minecraftName;
    }

    public String displayName() {
        return minecraftName.isBlank() ? username : minecraftName;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    Account withFailures(int attempts, Instant lockUntil) {
        return new Account(username, minecraftName, passwordHash, createdAt, attempts, lockUntil);
    }

    public Account withMinecraftName(String name) {
        return new Account(username, name, passwordHash, createdAt, failedAttempts, lockedUntil);
    }
}
