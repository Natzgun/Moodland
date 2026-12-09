package com.moodland.domain;

import com.moodland.domain.auth.*;
import com.moodland.infrastructure.security.Pbkdf2PasswordHasher;
import com.moodland.domain.port.AccountRepository;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    private final Map<String, Account> stored = new HashMap<>();
    private final AccountRepository repository = new AccountRepository() {
        @Override
        public Optional<Account> find(String username) {
            return Optional.ofNullable(stored.get(username.toLowerCase(Locale.ROOT)));
        }

        @Override
        public void save(Account account) {
            stored.put(account.username().toLowerCase(Locale.ROOT), account);
        }
    };
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    };
    private final AuthService auth = new AuthService(repository, new Pbkdf2PasswordHasher(1_000), clock);

    private static char[] password(String value) {
        return value.toCharArray();
    }

    @Test
    void registersAndLogsIn() {
        auth.register("steve", password("diamante123"), "Steve");

        assertEquals("steve", auth.login("STEVE", password("diamante123")).username());
    }

    @Test
    void neverStoresThePlainPassword() {
        auth.register("steve", password("diamante123"), "");

        assertFalse(stored.get("steve").passwordHash().contains("diamante123"));
    }

    @Test
    void rejectsWrongPasswordAndUnknownUserWithTheSameMessage() {
        auth.register("steve", password("diamante123"), "");

        var wrong = assertThrows(AuthException.class, () -> auth.login("steve", password("nope-nope")));
        var unknown = assertThrows(AuthException.class, () -> auth.login("alex", password("nope-nope")));

        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @Test
    void locksTheAccountAfterRepeatedFailuresAndUnlocksLater() {
        auth.register("steve", password("diamante123"), "");
        for (int i = 0; i < 5; i++) {
            assertThrows(AuthException.class, () -> auth.login("steve", password("bad-password")));
        }

        assertThrows(AuthException.class, () -> auth.login("steve", password("diamante123")));
        now = now.plus(Duration.ofMinutes(6));
        assertDoesNotThrow(() -> auth.login("steve", password("diamante123")));
    }

    @Test
    void validatesRegistration() {
        auth.register("steve", password("diamante123"), "");

        assertThrows(AuthException.class, () -> auth.register("Steve", password("diamante123"), ""));
        assertThrows(AuthException.class, () -> auth.register("alex", password("short"), ""));
        assertThrows(AuthException.class, () -> auth.register("../x", password("diamante123"), ""));
    }
}
