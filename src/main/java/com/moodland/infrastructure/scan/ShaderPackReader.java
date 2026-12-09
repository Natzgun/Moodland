package com.moodland.infrastructure.scan;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;

import java.util.Optional;
import java.util.regex.Pattern;

/** Shader packs (Iris/OptiFine) are zips with a {@code shaders/} folder at the root or one level deep. */
public final class ShaderPackReader implements ContentReader {

    private static final Pattern SHADERS_FOLDER = Pattern.compile("^([^/]+/)?shaders/.+");

    @Override
    public Optional<ContentItem.Builder> read(ZipContent zip) {
        var isShader = zip.names().stream()
                .filter(name -> !name.startsWith("assets/"))
                .anyMatch(name -> SHADERS_FOLDER.matcher(name).matches());
        if (!isShader) {
            return Optional.empty();
        }
        return Optional.of(ContentItem.builder(ContentType.SHADER, NameGuess.id(zip.fileName()))
                .name(NameGuess.displayName(zip.fileName()))
                .version(NameGuess.version(zip.fileName())));
    }
}
