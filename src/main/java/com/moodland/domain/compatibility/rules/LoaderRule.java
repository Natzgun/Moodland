package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.model.Issue;
import com.moodland.domain.model.Loader;

import java.util.ArrayList;
import java.util.List;

/** Mods must be built for a loader the modpack actually runs. */
public final class LoaderRule implements CompatibilityRule {

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var target = context.target().loader();
        var mods = context.mods();
        if (mods.isEmpty()) {
            return List.of();
        }
        if (!target.supportsMods()) {
            return List.of(Issue.error("Loader",
                    "Minecraft %s no puede cargar mods (%d seleccionados). Elige Fabric, Quilt, Forge o NeoForge."
                            .formatted(target.displayName(), mods.size())));
        }
        var issues = new ArrayList<Issue>();
        for (var mod : mods) {
            if (mod.loader() == Loader.UNKNOWN) {
                issues.add(Issue.warning(mod.displayName(), "No se pudo identificar para qué loader fue hecho."));
            } else if (!target.canRun(mod.loader())) {
                issues.add(Issue.error(mod.displayName(), "Es un mod de %s y el modpack usa %s."
                        .formatted(mod.loader().displayName(), target.displayName())));
            }
        }
        return issues;
    }
}
