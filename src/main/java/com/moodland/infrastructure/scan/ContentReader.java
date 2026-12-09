package com.moodland.infrastructure.scan;

import com.moodland.domain.model.ContentItem;

import java.util.Optional;

/** Strategy that recognises one content format and reads its metadata. */
@FunctionalInterface
public interface ContentReader {

    Optional<ContentItem.Builder> read(ZipContent zip);
}
