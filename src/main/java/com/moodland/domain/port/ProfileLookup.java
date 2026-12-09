package com.moodland.domain.port;

import java.util.Optional;

/** Resolves premium Minecraft account names. */
public interface ProfileLookup {

    record MinecraftProfile(String id, String name) {
    }

    Optional<MinecraftProfile> find(String name);
}
