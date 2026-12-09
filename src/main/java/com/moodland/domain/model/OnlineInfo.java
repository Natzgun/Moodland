package com.moodland.domain.model;

import java.util.List;

/** Metadata published on Modrinth for the exact file the user has. */
public record OnlineInfo(
        String projectId,
        String slug,
        String title,
        String description,
        String iconUrl,
        List<String> gameVersions,
        List<String> loaders,
        List<String> categories) {

    public OnlineInfo {
        gameVersions = List.copyOf(gameVersions);
        loaders = List.copyOf(loaders);
        categories = List.copyOf(categories);
    }

    public String pageUrl(ContentType type) {
        return "https://modrinth.com/" + type.modrinthType() + "/" + (slug == null || slug.isBlank() ? projectId : slug);
    }
}
