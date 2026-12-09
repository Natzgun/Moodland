package com.moodland.domain.model;

/** A mod id (and its version) made available by a file, either itself or a jar bundled inside it. */
public record ProvidedMod(String id, String version) {
}
