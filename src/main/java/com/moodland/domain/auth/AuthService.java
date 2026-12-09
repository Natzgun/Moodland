package com.moodland.domain.auth;

import com.moodland.domain.port.AccountRepository;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.regex.Pattern;

/** Local sign up / sign in, with lockout after repeated failures. */
public final class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 128;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern MINECRAFT_NAME = Pattern.compile("[A-Za-z0-9_]{0,16}");
    private static final String INVALID_CREDENTIALS = "Usuario o contraseña incorrectos.";

    private final AccountRepository accounts;
    private final PasswordHasher hasher;
    private final Clock clock;
    private volatile String dummyHash;

    public AuthService(AccountRepository accounts, PasswordHasher hasher, Clock clock) {
        this.accounts = accounts;
        this.hasher = hasher;
        this.clock = clock;
    }

    public Account register(String username, char[] password, String minecraftName) {
        try {
            var name = username == null ? "" : username.strip();
            if (!USERNAME.matcher(name).matches()) {
                throw new AuthException("El usuario debe tener de 3 a 16 caracteres: letras, números o _.");
            }
            var mcName = minecraftName == null ? "" : minecraftName.strip();
            if (!MINECRAFT_NAME.matcher(mcName).matches()) {
                throw new AuthException("El nombre de Minecraft solo admite letras, números y _ (máx. 16).");
            }
            if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
                throw new AuthException("La contraseña debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres.");
            }
            if (accounts.find(name).isPresent()) {
                throw new AuthException("Ese usuario ya existe.");
            }
            var account = new Account(name, mcName, hasher.hash(password), clock.instant(), 0, null);
            accounts.save(account);
            return account;
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public Account login(String username, char[] password) {
        try {
            var found = accounts.find(username == null ? "" : username.strip());
            if (found.isEmpty()) {
                hasher.verify(password, dummyHash());
                throw new AuthException(INVALID_CREDENTIALS);
            }
            var account = found.get();
            var now = clock.instant();
            if (account.isLocked(now)) {
                var minutes = Math.max(1, Duration.between(now, account.lockedUntil()).toMinutes() + 1);
                throw new AuthException("Demasiados intentos fallidos. Intenta de nuevo en " + minutes + " min.");
            }
            if (!hasher.verify(password, account.passwordHash())) {
                registerFailure(account);
                throw new AuthException(INVALID_CREDENTIALS);
            }
            var clean = account.withFailures(0, null);
            accounts.save(clean);
            return clean;
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public Account updateMinecraftName(Account account, String minecraftName) {
        var name = minecraftName == null ? "" : minecraftName.strip();
        if (!MINECRAFT_NAME.matcher(name).matches()) {
            throw new AuthException("El nombre de Minecraft solo admite letras, números y _ (máx. 16).");
        }
        var current = accounts.find(account.username()).orElse(account);
        var updated = current.withMinecraftName(name);
        accounts.save(updated);
        return updated;
    }

    private void registerFailure(Account account) {
        var lockExpired = account.lockedUntil() != null;
        var attempts = (lockExpired ? 0 : account.failedAttempts()) + 1;
        var updated = attempts >= MAX_FAILED_ATTEMPTS
                ? account.withFailures(0, clock.instant().plus(LOCK_DURATION))
                : account.withFailures(attempts, null);
        accounts.save(updated);
    }

    /** Hash checked for unknown users so that response time does not reveal which users exist. */
    private String dummyHash() {
        if (dummyHash == null) {
            dummyHash = hasher.hash("moodland-timing-guard".toCharArray());
        }
        return dummyHash;
    }
}
