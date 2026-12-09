package com.moodland.domain.model;

/**
 * The game a selection of content must run on.
 *
 * @param resourcePackFormat pack format of that Minecraft version, or 0 when unknown
 */
public record GameTarget(String minecraftVersion, Loader loader, String loaderVersion, int resourcePackFormat) {

    public boolean knowsPackFormat() {
        return resourcePackFormat > 0;
    }
}
