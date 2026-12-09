package com.moodland.domain.port;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** The local installation managed by the official launcher. */
public interface MinecraftInstallation {

    Path directory();

    boolean exists();

    /** Version ids installed in the launcher (vanilla and modded). */
    List<String> installedVersions();

    /** Minecraft profile name of the account currently selected in the launcher. */
    Optional<String> activeProfileName();

    /** Resource pack format of a Minecraft version, or 0 when unknown. */
    int resourcePackFormat(String minecraftVersion);
}
