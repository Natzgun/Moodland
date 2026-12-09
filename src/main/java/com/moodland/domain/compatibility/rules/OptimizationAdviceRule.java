package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Issue;

import java.util.List;
import java.util.Set;

/** Friendly suggestions that are not errors. */
public final class OptimizationAdviceRule implements CompatibilityRule {

    private static final Set<String> RENDER_OPTIMIZERS = Set.of("sodium", "embeddium", "rubidium", "optifine", "optifabric");

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var target = context.target();
        if (!target.loader().supportsMods() || context.anyProvided(RENDER_OPTIMIZERS)) {
            return List.of();
        }
        var heavy = !context.ofType(ContentType.SHADER).isEmpty() || context.mods().size() >= 10;
        if (!heavy) {
            return List.of();
        }
        return List.of(Issue.info("Rendimiento",
                "Añade Sodium (Fabric/Quilt) o Embeddium (Forge/NeoForge): suele duplicar los FPS."));
    }
}
