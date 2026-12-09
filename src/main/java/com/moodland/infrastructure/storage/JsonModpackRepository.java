package com.moodland.infrastructure.storage;

import com.moodland.domain.model.Modpack;
import com.moodland.domain.port.ModpackRepository;
import com.moodland.infrastructure.json.Json;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** One JSON file per modpack. */
public final class JsonModpackRepository implements ModpackRepository {

    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final Path directory;

    public JsonModpackRepository(Path directory) {
        this.directory = directory;
    }

    @Override
    public List<Modpack> findAll() {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (var files = Files.list(directory)) {
            return files.filter(path -> path.toString().endsWith(".json"))
                    .map(JsonModpackRepository::read)
                    .flatMap(Optional::stream)
                    .sorted(Comparator.comparing(Modpack::updatedAt).reversed())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void save(Modpack modpack) {
        AtomicFiles.write(fileOf(modpack.id()), Json.mapper().writeValueAsBytes(modpack));
    }

    @Override
    public void delete(String modpackId) {
        try {
            Files.deleteIfExists(fileOf(modpackId));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path fileOf(String id) {
        if (!SAFE_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Id de modpack inválido: " + id);
        }
        return directory.resolve(id + ".json");
    }

    private static Optional<Modpack> read(Path file) {
        try {
            return Optional.of(Json.mapper().readValue(Files.readString(file), Modpack.class));
        } catch (IOException | JacksonException _) {
            return Optional.empty();
        }
    }
}
