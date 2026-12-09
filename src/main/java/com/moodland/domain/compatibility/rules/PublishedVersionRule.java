package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Issue;
import com.moodland.domain.model.Loader;
import com.moodland.domain.model.OnlineInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Uses what the author published on Modrinth for this exact file. */
public final class PublishedVersionRule implements CompatibilityRule {

    private static final int MAX_LISTED_VERSIONS = 4;

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var issues = new ArrayList<Issue>();
        var target = context.target();
        for (var item : context.items()) {
            var info = item.onlineInfo();
            if (info.isEmpty()) {
                continue;
            }
            gameVersionIssue(item, info.get(), target.minecraftVersion()).ifPresent(issues::add);
            if (item.type() == ContentType.MOD) {
                loaderIssue(item, info.get(), target.loader()).ifPresent(issues::add);
            }
        }
        return issues;
    }

    private static Optional<Issue> gameVersionIssue(ContentItem item, OnlineInfo info, String version) {
        var versions = info.gameVersions();
        if (versions.isEmpty() || versions.contains(version)) {
            return Optional.empty();
        }
        // Packs and shaders rarely break between patch releases (26.1 → 26.1.2); mods do.
        if (item.type() != ContentType.MOD && versions.stream().anyMatch(listed -> family(listed).equals(family(version)))) {
            return Optional.empty();
        }
        var shown = versions.size() > MAX_LISTED_VERSIONS ? versions.subList(versions.size() - MAX_LISTED_VERSIONS, versions.size()) : versions;
        var message = "Según Modrinth este archivo es para %s, no para %s.".formatted(String.join(", ", shown), version);
        return Optional.of(switch (item.type()) {
            case MOD -> Issue.warning(item.displayName(), message);
            case RESOURCE_PACK -> Issue.warning(item.displayName(), message + " Revisa que las texturas se vean bien.");
            case SHADER -> Issue.info(item.displayName(), message + " Los shaders suelen funcionar igual con Iris.");
        });
    }

    /** "26.1.2" → "26.1", "1.21.4" → "1.21". */
    private static String family(String version) {
        var parts = version.split("\\.");
        return parts.length >= 2 ? parts[0] + "." + parts[1] : version;
    }

    private static Optional<Issue> loaderIssue(ContentItem item, OnlineInfo info, Loader loader) {
        if (info.loaders().isEmpty() || !loader.supportsMods()) {
            return Optional.empty();
        }
        var supported = loader.runnableMods().stream().anyMatch(l -> info.loaders().contains(l.modrinthId()));
        return supported ? Optional.empty() : Optional.of(Issue.warning(item.displayName(),
                "Según Modrinth es para %s, no para %s.".formatted(String.join(", ", info.loaders()), loader.displayName())));
    }
}
