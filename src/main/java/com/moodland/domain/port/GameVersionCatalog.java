package com.moodland.domain.port;

import com.moodland.domain.model.Loader;

import java.util.List;

/** Public information about Minecraft releases and loader versions. */
public interface GameVersionCatalog {

    /** Release versions, newest first. */
    List<String> minecraftReleases();

    /** Loader versions available for a Minecraft version, newest/stable first. */
    List<String> loaderVersions(Loader loader, String minecraftVersion);
}
