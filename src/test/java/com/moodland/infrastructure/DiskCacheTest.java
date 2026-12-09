package com.moodland.infrastructure;

import com.moodland.infrastructure.cache.DiskCache;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.type.TypeReference;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DiskCacheTest {

    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {
    };

    @TempDir
    Path temp;
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    };
    private final AtomicInteger loads = new AtomicInteger();

    private List<String> load() {
        loads.incrementAndGet();
        return List.of("26.1.2", "26.1.1");
    }

    @Test
    void loadsOnceWhileFresh() {
        var cache = new DiskCache(temp, clock);

        cache.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        var value = cache.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);

        assertEquals(List.of("26.1.2", "26.1.1"), value);
        assertEquals(1, loads.get());
    }

    @Test
    void reloadsWhenExpiredAndSurvivesRestarts() {
        new DiskCache(temp, clock).getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        var restarted = new DiskCache(temp, clock);

        restarted.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        assertEquals(1, loads.get());

        now = now.plus(Duration.ofHours(2));
        restarted.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        assertEquals(2, loads.get());
    }

    @Test
    void servesStaleDataWhenOffline() {
        var cache = new DiskCache(temp, clock);
        cache.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        now = now.plus(Duration.ofDays(3));

        var value = cache.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, () -> {
            throw new IllegalStateException("offline");
        });

        assertEquals(List.of("26.1.2", "26.1.1"), value);
    }

    @Test
    void propagatesFailureWithoutStaleData() {
        var cache = new DiskCache(temp, clock);

        assertThrows(IllegalStateException.class, () -> cache.getOrLoad("x", "y", Duration.ofHours(1), STRINGS, () -> {
            throw new IllegalStateException("offline");
        }));
    }

    @Test
    void clearRemovesEverything() {
        var cache = new DiskCache(temp, clock);
        cache.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        assertEquals(1, cache.stats().entries());

        cache.clear();

        assertEquals(0, cache.stats().entries());
        cache.getOrLoad("versions", "all", Duration.ofHours(1), STRINGS, this::load);
        assertEquals(2, loads.get());
    }
}
