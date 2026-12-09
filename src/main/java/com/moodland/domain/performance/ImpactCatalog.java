package com.moodland.domain.performance;

import com.moodland.domain.model.ContentItem;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Known performance impact of popular content, used by the FPS estimator. */
public final class ImpactCatalog {

    /** FPS multiplier of well known optimization mods. */
    private static final Map<String, Double> OPTIMIZERS = Map.ofEntries(
            Map.entry("sodium", 1.9), Map.entry("embeddium", 1.8), Map.entry("rubidium", 1.7),
            Map.entry("vulkanmod", 1.6), Map.entry("optifine", 1.4), Map.entry("optifabric", 1.4),
            Map.entry("nvidium", 1.25), Map.entry("immediatelyfast", 1.12), Map.entry("entityculling", 1.1),
            Map.entry("moreculling", 1.05), Map.entry("badoptimizations", 1.05), Map.entry("enhancedblockentities", 1.05),
            Map.entry("lithium", 1.04), Map.entry("c2me", 1.03), Map.entry("ferritecore", 1.0),
            Map.entry("modernfix", 1.0), Map.entry("dynamic_fps", 1.0), Map.entry("krypton", 1.0));

    /** Mods that reduce memory usage (fraction saved). */
    private static final Map<String, Double> MEMORY_SAVERS = Map.of("ferritecore", 0.15, "modernfix", 0.10);

    /** Mods known to be heavier than average (FPS multiplier). */
    private static final Map<String, Double> HEAVY_MODS = Map.of(
            "distanthorizons", 0.6, "physicsmod", 0.6, "valkyrienskies", 0.8, "create", 0.85,
            "journeymap", 0.95, "xaerominimap", 0.97, "alexsmobs", 0.95, "iris", 0.98);

    private static final Set<String> LIBRARY_HINTS = Set.of("api", "lib", "config", "core", "kotlin", "architectury");

    /** Ordered from most to least specific: first match wins. */
    private static final List<Map.Entry<String, Double>> SHADERS = List.of(
            Map.entry("ptgi", 0.15), Map.entry("rethinking voxels", 0.25), Map.entry("seus", 0.25),
            Map.entry("solas", 0.33), Map.entry("bliss", 0.35), Map.entry("photon", 0.35), Map.entry("lux", 0.4),
            Map.entry("sildur's enhanced", 0.4), Map.entry("complementary", 0.42), Map.entry("bsl", 0.42),
            Map.entry("sildur", 0.5), Map.entry("makeup", 0.55), Map.entry("nostalgia", 0.55),
            Map.entry("vanilla plus", 0.7), Map.entry("vanillaplus", 0.7), Map.entry("lite", 0.65),
            Map.entry("potato", 0.75), Map.entry("basic", 0.7));
    private static final double DEFAULT_SHADER = 0.45;

    private static final Pattern RESOLUTION = Pattern.compile("(?<!\\d)(16|32|64|128|256|512)\\s*x(?!\\d)");

    private ImpactCatalog() {
    }

    public static Optional<Double> optimizerMultiplier(ContentItem mod) {
        return Optional.ofNullable(OPTIMIZERS.get(key(mod)));
    }

    public static double memorySaving(ContentItem mod) {
        return MEMORY_SAVERS.getOrDefault(key(mod), 0.0);
    }

    public static double modMultiplier(ContentItem mod) {
        var key = key(mod);
        if (HEAVY_MODS.containsKey(key)) {
            return HEAVY_MODS.get(key);
        }
        return LIBRARY_HINTS.stream().anyMatch(key::contains) ? 0.999 : 0.996;
    }

    public static double shaderMultiplier(ContentItem shader) {
        var name = (shader.displayName() + " " + shader.fileName()).toLowerCase(Locale.ROOT).replace('_', ' ');
        return SHADERS.stream()
                .filter(entry -> name.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(DEFAULT_SHADER);
    }

    /** Texture resolution guessed from the pack name ("Faithful 64x" → 64), 16 by default. */
    public static int textureResolution(ContentItem pack) {
        var matcher = RESOLUTION.matcher((pack.displayName() + " " + pack.fileName()).toLowerCase(Locale.ROOT));
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : 16;
    }

    private static String key(ContentItem mod) {
        return mod.id().toLowerCase(Locale.ROOT).replace("-", "");
    }
}
