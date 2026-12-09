package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Issue;

import java.util.List;

/** Resource packs declare which pack formats (game versions) they were made for. */
public final class ResourcePackFormatRule implements CompatibilityRule {

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var target = context.target();
        if (!target.knowsPackFormat()) {
            return List.of();
        }
        return context.ofType(ContentType.RESOURCE_PACK).stream()
                .filter(pack -> pack.packFormatRange().map(range -> !range.contains(target.resourcePackFormat())).orElse(false))
                .map(pack -> Issue.warning(pack.displayName(),
                        "Hecho para el formato %s y Minecraft %s usa el %d: puede que algunas texturas no se vean bien."
                                .formatted(pack.packFormats(), target.minecraftVersion(), target.resourcePackFormat())))
                .toList();
    }
}
