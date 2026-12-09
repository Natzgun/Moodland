package com.moodland.infrastructure.launcher;

import com.moodland.domain.model.Loader;
import tools.jackson.databind.JsonNode;

import java.util.Optional;

/** Provides the launcher version JSON that makes a loader (Fabric, Quilt) playable. */
@FunctionalInterface
public interface LoaderProfileSource {
    Optional<JsonNode> profile(Loader loader, String minecraftVersion, String loaderVersion);
}
