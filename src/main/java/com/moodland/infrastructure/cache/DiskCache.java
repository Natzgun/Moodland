package com.moodland.infrastructure.cache;

import com.moodland.infrastructure.json.Json;
import com.moodland.infrastructure.storage.AtomicFiles;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Two-level (memory + JSON files) cache with time-to-live. When refreshing fails (for example
 * without internet) the last known value is served, so the app keeps working offline.
 */
public final class DiskCache {

    private final Path directory;
    private final Clock clock;
    private final Map<Path, Entry> memory = new ConcurrentHashMap<>();

    private record Entry(Instant storedAt, JsonNode value) {
    }

    public record Stats(long entries, long bytes) {
    }

    public DiskCache(Path directory, Clock clock) {
        this.directory = directory;
        this.clock = clock;
    }

    public <T> T getOrLoad(String namespace, String key, Duration ttl, TypeReference<T> type, Supplier<T> loader) {
        var file = fileFor(namespace, key);
        var cached = read(file);
        if (cached.isPresent() && isFresh(cached.get(), ttl)) {
            return convert(cached.get().value(), type);
        }
        try {
            var value = loader.get();
            put(file, value);
            return value;
        } catch (RuntimeException e) {
            if (cached.isPresent()) {
                return convert(cached.get().value(), type);
            }
            throw e;
        }
    }

    public <T> Optional<T> getIfFresh(String namespace, String key, Duration ttl, TypeReference<T> type) {
        return read(fileFor(namespace, key)).filter(entry -> isFresh(entry, ttl)).map(entry -> convert(entry.value(), type));
    }

    public void put(String namespace, String key, Object value) {
        put(fileFor(namespace, key), value);
    }

    public Stats stats() {
        if (!Files.isDirectory(directory)) {
            return new Stats(0, 0);
        }
        try (var files = Files.walk(directory)) {
            var sizes = files.filter(path -> path.toString().endsWith(".json")).mapToLong(DiskCache::sizeOf).toArray();
            return new Stats(sizes.length, java.util.Arrays.stream(sizes).sum());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void clear() {
        memory.clear();
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (var files = Files.walk(directory)) {
            files.sorted(Comparator.reverseOrder()).filter(path -> !path.equals(directory)).forEach(DiskCache::deleteQuietly);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void put(Path file, Object value) {
        var mapper = Json.mapper();
        var entry = new Entry(clock.instant(), mapper.valueToTree(value));
        var envelope = mapper.createObjectNode();
        envelope.put("storedAt", entry.storedAt().toString());
        envelope.set("value", entry.value());
        AtomicFiles.write(file, mapper.writeValueAsBytes(envelope));
        memory.put(file, entry);
    }

    private Optional<Entry> read(Path file) {
        var inMemory = memory.get(file);
        if (inMemory != null) {
            return Optional.of(inMemory);
        }
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            var envelope = Json.mapper().readTree(Files.readString(file));
            var entry = new Entry(Instant.parse(envelope.path("storedAt").asString()), envelope.path("value"));
            memory.put(file, entry);
            return Optional.of(entry);
        } catch (IOException | JacksonException | DateTimeParseException _) {
            return Optional.empty();
        }
    }

    private boolean isFresh(Entry entry, Duration ttl) {
        return entry.storedAt().plus(ttl).isAfter(clock.instant());
    }

    private static <T> T convert(JsonNode node, TypeReference<T> type) {
        return Json.mapper().convertValue(node, type);
    }

    private Path fileFor(String namespace, String key) {
        return directory.resolve(namespace.replaceAll("[^a-z0-9-]", "_")).resolve(sha256(key) + ".json");
    }

    private static String sha256(String value) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static long sizeOf(Path path) {
        try {
            return Files.size(path);
        } catch (IOException _) {
            return 0;
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException _) {
            // A file in use is left for the next clear.
        }
    }
}
