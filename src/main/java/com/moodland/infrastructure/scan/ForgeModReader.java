package com.moodland.infrastructure.scan;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Dependency;
import com.moodland.domain.model.Loader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.jar.Manifest;

/** Reads Forge ({@code META-INF/mods.toml}) and NeoForge ({@code META-INF/neoforge.mods.toml}) mods. */
public final class ForgeModReader implements ContentReader {

    private static final String NEOFORGE_TOML = "META-INF/neoforge.mods.toml";
    private static final String FORGE_TOML = "META-INF/mods.toml";

    @Override
    public Optional<ContentItem.Builder> read(ZipContent zip) {
        if (zip.has(NEOFORGE_TOML)) {
            return zip.text(NEOFORGE_TOML).map(toml -> toItem(MiniToml.parse(toml), Loader.NEOFORGE, zip));
        }
        return zip.text(FORGE_TOML).map(toml -> {
            var tables = MiniToml.parse(toml);
            var neoforge = tables.stream().anyMatch(table -> table.get("modId").equals("neoforge"));
            return toItem(tables, neoforge ? Loader.NEOFORGE : Loader.FORGE, zip);
        });
    }

    private static ContentItem.Builder toItem(List<MiniToml.Table> tables, Loader loader, ZipContent zip) {
        var root = tables.getFirst();
        var mod = tables.stream().filter(table -> table.path().equals("mods")).findFirst().orElse(root);
        var id = mod.get("modId").isBlank() ? NameGuess.id(zip.fileName()) : mod.get("modId");
        var builder = ContentItem.builder(ContentType.MOD, id)
                .name(mod.get("displayName").isBlank() ? id : mod.get("displayName"))
                .version(resolveVersion(mod.get("version"), zip))
                .loader(loader)
                .description(mod.get("description"))
                .authors(mod.get("authors").isBlank() ? List.of() : List.of(mod.get("authors")));
        var logo = mod.get("logoFile").isBlank() ? root.get("logoFile") : mod.get("logoFile");
        if (!logo.isBlank()) {
            builder.iconPath(logo);
        }
        tables.stream().filter(table -> table.path().equals("dependencies." + id)).forEach(table -> {
            var dependency = new Dependency(table.get("modId"), table.get("versionRange").isBlank() ? List.of() : List.of(table.get("versionRange")));
            var type = table.get("type").toLowerCase(Locale.ROOT);
            if (type.equals("incompatible")) {
                builder.breaks(dependency);
            } else if (type.equals("required") || table.get("mandatory").equals("true")) {
                builder.depends(dependency);
            }
        });
        return builder;
    }

    private static String resolveVersion(String declared, ZipContent zip) {
        if (!declared.startsWith("${")) {
            return declared;
        }
        return zip.bytes("META-INF/MANIFEST.MF").map(bytes -> {
            try {
                var value = new Manifest(new ByteArrayInputStream(bytes)).getMainAttributes().getValue("Implementation-Version");
                return value == null ? "" : value;
            } catch (IOException _) {
                return "";
            }
        }).orElse("");
    }
}
