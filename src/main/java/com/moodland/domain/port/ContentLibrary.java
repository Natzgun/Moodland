package com.moodland.domain.port;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** The user's collection of mods, resource packs and shaders stored on disk. */
public interface ContentLibrary {

    List<ContentItem> scan();

    Path directory(ContentType type);

    Path pathOf(ContentItem item);

    /** Copies a file into the library, detecting its type. Empty when it is not Minecraft content. */
    Optional<ContentItem> importFile(Path source);

    void delete(ContentItem item);

    Optional<byte[]> readIcon(ContentItem item);
}
