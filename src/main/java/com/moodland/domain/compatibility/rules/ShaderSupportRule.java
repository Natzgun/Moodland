package com.moodland.domain.compatibility.rules;

import com.moodland.domain.compatibility.CompatibilityContext;
import com.moodland.domain.compatibility.CompatibilityRule;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Issue;

import java.util.List;
import java.util.Set;

/** Shader packs need a shader loader mod (Iris, Oculus or OptiFine). */
public final class ShaderSupportRule implements CompatibilityRule {

    public static final Set<String> SHADER_LOADERS = Set.of("iris", "oculus", "optifine", "optifabric");

    @Override
    public List<Issue> evaluate(CompatibilityContext context) {
        var shaders = context.ofType(ContentType.SHADER);
        if (shaders.isEmpty() || context.anyProvided(SHADER_LOADERS)) {
            return List.of();
        }
        var hint = context.target().loader().supportsMods()
                ? "Añade Iris (Fabric/Quilt) u Oculus (Forge/NeoForge) para poder usarlo."
                : "Minecraft Vanilla no soporta shaders: usa Fabric con Iris y Sodium.";
        return List.of(Issue.error(shaders.getFirst().displayName(), "Los shaders necesitan un cargador de shaders. " + hint));
    }
}
