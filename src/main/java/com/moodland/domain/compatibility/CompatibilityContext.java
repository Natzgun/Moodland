package com.moodland.domain.compatibility;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.GameTarget;
import com.moodland.domain.model.Loader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The selection under evaluation plus an index of which mod ids are available and from where. */
public final class CompatibilityContext {

    /** Ids that describe the platform rather than another mod. */
    public static final Set<String> PLATFORM_IDS = Set.of(
            "minecraft", "java", "fabricloader", "fabric-loader", "quilt_loader", "forge", "neoforge");

    private final GameTarget target;
    private final List<ContentItem> items;
    private final Map<String, List<Provider>> providers = new HashMap<>();

    /** A mod id made available by a content item. */
    public record Provider(String version, ContentItem owner) {
    }

    public CompatibilityContext(GameTarget target, List<ContentItem> items) {
        this.target = target;
        this.items = List.copyOf(items);
        mods().forEach(item -> item.allProvided().forEach(provided ->
                providers.computeIfAbsent(provided.id(), _ -> new ArrayList<>())
                        .add(new Provider(provided.version(), item))));
    }

    public GameTarget target() {
        return target;
    }

    public List<ContentItem> items() {
        return items;
    }

    public List<ContentItem> ofType(ContentType type) {
        return items.stream().filter(item -> item.type() == type).toList();
    }

    public List<ContentItem> mods() {
        return ofType(ContentType.MOD);
    }

    public List<Provider> providersOf(String modId) {
        return providers.getOrDefault(modId, List.of());
    }

    public boolean isProvided(String modId) {
        return providers.containsKey(modId);
    }

    public boolean anyProvided(Set<String> modIds) {
        return modIds.stream().anyMatch(this::isProvided);
    }

    /** Version of a platform component, or empty when not known for this target. */
    public String platformVersion(String platformId) {
        return switch (platformId) {
            case "minecraft" -> target.minecraftVersion();
            case "fabricloader", "fabric-loader" -> target.loader() == Loader.FABRIC ? target.loaderVersion() : "";
            case "quilt_loader" -> target.loader() == Loader.QUILT ? target.loaderVersion() : "";
            case "forge" -> target.loader() == Loader.FORGE ? target.loaderVersion() : "";
            case "neoforge" -> target.loader() == Loader.NEOFORGE ? target.loaderVersion() : "";
            default -> "";
        };
    }
}
