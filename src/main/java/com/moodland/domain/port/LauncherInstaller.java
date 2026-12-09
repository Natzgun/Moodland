package com.moodland.domain.port;

import com.moodland.domain.model.Modpack;

import java.nio.file.Path;
import java.util.List;

/** Makes a modpack playable from the official launcher. */
public interface LauncherInstaller {

    /** Files of the modpack, resource packs ordered from highest priority. */
    record Bundle(Modpack modpack, List<Path> mods, List<Path> resourcePacks, Path shader) {
        public Bundle {
            mods = List.copyOf(mods);
            resourcePacks = List.copyOf(resourcePacks);
        }
    }

    record Result(Path instanceDirectory, String profileName, String versionId, List<String> notes) {
        public Result {
            notes = List.copyOf(notes);
        }
    }

    Result install(Bundle bundle);
}
