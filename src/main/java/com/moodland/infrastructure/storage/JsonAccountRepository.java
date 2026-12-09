package com.moodland.infrastructure.storage;

import com.moodland.domain.auth.Account;
import com.moodland.domain.port.AccountRepository;
import com.moodland.infrastructure.json.Json;
import tools.jackson.core.type.TypeReference;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** All accounts in one JSON file keyed by lower-case username. */
public final class JsonAccountRepository implements AccountRepository {

    private static final TypeReference<TreeMap<String, Account>> TYPE = new TypeReference<>() {
    };

    private final Path file;

    public JsonAccountRepository(Path file) {
        this.file = file;
    }

    @Override
    public synchronized Optional<Account> find(String username) {
        return Optional.ofNullable(load().get(key(username)));
    }

    @Override
    public synchronized void save(Account account) {
        var accounts = load();
        accounts.put(key(account.username()), account);
        AtomicFiles.write(file, Json.mapper().writeValueAsBytes(accounts));
    }

    private Map<String, Account> load() {
        if (!Files.exists(file)) {
            return new TreeMap<>();
        }
        try {
            return Json.mapper().readValue(Files.readString(file), TYPE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String key(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }
}
