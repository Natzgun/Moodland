package com.moodland.infrastructure;

import com.moodland.domain.auth.Account;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.infrastructure.storage.JsonAccountRepository;
import com.moodland.infrastructure.storage.JsonModpackRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsonRepositoriesTest {

    @TempDir
    Path temp;

    @Test
    void modpacksSurviveARoundTrip() {
        var repository = new JsonModpackRepository(temp.resolve("modpacks"));
        var now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        var modpack = Modpack.create("Survival", "26.1.2", Loader.FABRIC, now).withMods(List.of("sodium.jar"));

        repository.save(modpack);

        assertEquals(List.of(modpack), new JsonModpackRepository(temp.resolve("modpacks")).findAll());
        repository.delete(modpack.id());
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void accountsAreFoundIgnoringCase() {
        var repository = new JsonAccountRepository(temp.resolve("accounts.json"));
        var account = new Account("Steve", "Notch", "hash", Instant.now().truncatedTo(ChronoUnit.MILLIS), 0, null);

        repository.save(account);

        assertEquals(account, new JsonAccountRepository(temp.resolve("accounts.json")).find("STEVE").orElseThrow());
    }
}
