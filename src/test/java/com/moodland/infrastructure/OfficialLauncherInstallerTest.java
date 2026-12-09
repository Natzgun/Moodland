package com.moodland.infrastructure;

import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.port.LauncherInstaller.Bundle;
import com.moodland.infrastructure.json.Json;
import com.moodland.infrastructure.launcher.InstallException;
import com.moodland.infrastructure.launcher.MinecraftDirectory;
import com.moodland.infrastructure.launcher.OfficialLauncherInstaller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class OfficialLauncherInstallerTest {

    @TempDir
    Path temp;
    private Path minecraft;
    private Path library;
    private OfficialLauncherInstaller installer;

    @BeforeEach
    void setUp() throws Exception {
        minecraft = Files.createDirectories(temp.resolve(".minecraft"));
        library = Files.createDirectories(temp.resolve("library"));
        Files.writeString(minecraft.resolve("launcher_profiles.json"), """
                {"profiles": {"abc": {"name": "Mine", "type": "custom", "lastVersionId": "1.21"}},
                 "settings": {"keep": true}, "version": 3}""");
        Files.writeString(minecraft.resolve("options.txt"), "renderDistance:8\nfov:0.5\nresourcePacks:[\"vanilla\"]\n");
        for (var name : List.of("a.jar", "b.jar", "p1.zip", "p2.zip", "s.zip")) {
            Files.writeString(library.resolve(name), name);
        }
        var directory = new MinecraftDirectory(() -> minecraft);
        installer = new OfficialLauncherInstaller(directory, (loader, mc, version) -> Optional.of(Json.mapper().readTree(
                "{\"id\": \"fabric-loader-%s-%s\", \"inheritsFrom\": \"%s\"}".formatted(version, mc, mc))),
                Clock.systemUTC());
    }

    private Modpack modpack(Loader loader, String loaderVersion) {
        var base = Modpack.create("Mi Pack Ñandú", "26.1.2", loader, Instant.now());
        return new Modpack(base.id(), base.name(), "", "26.1.2", loader, loaderVersion, List.of("a.jar", "b.jar"),
                List.of("p1.zip", "p2.zip"), "s.zip", 4096, 12, "Furnace", base.createdAt(), base.updatedAt());
    }

    private Bundle bundle(Modpack modpack, List<String> mods) {
        return new Bundle(modpack, mods.stream().map(library::resolve).toList(),
                List.of(library.resolve("p1.zip"), library.resolve("p2.zip")), library.resolve("s.zip"));
    }

    @Test
    void createsAPlayableInstallationForTheOfficialLauncher() throws Exception {
        var modpack = modpack(Loader.FABRIC, "0.19.2");

        var result = installer.install(bundle(modpack, List.of("a.jar", "b.jar")));

        var instance = result.instanceDirectory();
        assertEquals("fabric-loader-0.19.2-26.1.2", result.versionId());
        assertTrue(Files.exists(minecraft.resolve("versions/fabric-loader-0.19.2-26.1.2/fabric-loader-0.19.2-26.1.2.json")));
        assertTrue(Files.exists(instance.resolve("mods/a.jar")));
        assertTrue(Files.exists(instance.resolve("resourcepacks/p2.zip")));
        assertTrue(Files.exists(instance.resolve("shaderpacks/s.zip")));

        var options = Files.readAllLines(instance.resolve("options.txt"));
        assertTrue(options.contains("fov:0.5"));
        assertTrue(options.contains("renderDistance:12"));
        assertTrue(options.contains("resourcePacks:[\"vanilla\",\"file/p2.zip\",\"file/p1.zip\"]"));

        var iris = new Properties();
        try (var in = Files.newInputStream(instance.resolve("config/iris.properties"))) {
            iris.load(in);
        }
        assertEquals("s.zip", iris.getProperty("shaderPack"));
        assertEquals("true", iris.getProperty("enableShaders"));

        var profiles = Json.mapper().readTree(Files.readString(minecraft.resolve("launcher_profiles.json")));
        var profile = profiles.path("profiles").path("moodland-" + modpack.id());
        assertEquals("fabric-loader-0.19.2-26.1.2", profile.path("lastVersionId").asString());
        assertEquals(instance.toString(), profile.path("gameDir").asString());
        assertEquals("Furnace", profile.path("icon").asString());
        assertTrue(profile.path("javaArgs").asString().contains("-Xmx4096M"));
        assertEquals("Mine", profiles.path("profiles").path("abc").path("name").asString());
        assertTrue(profiles.path("settings").path("keep").asBoolean());
        assertTrue(Files.exists(minecraft.resolve("launcher_profiles.json.moodland-backup")));
    }

    @Test
    void reExportingRemovesContentNoLongerInTheModpack() {
        var modpack = modpack(Loader.FABRIC, "0.19.2");
        installer.install(bundle(modpack, List.of("a.jar", "b.jar")));

        var result = installer.install(bundle(modpack, List.of("a.jar")));

        assertTrue(Files.exists(result.instanceDirectory().resolve("mods/a.jar")));
        assertFalse(Files.exists(result.instanceDirectory().resolve("mods/b.jar")));
    }

    @Test
    void requiresForgeToBeInstalledWithItsOwnInstaller() {
        var modpack = modpack(Loader.FORGE, "26.1.2-forge-60.0.1");

        assertThrows(InstallException.class, () -> installer.install(bundle(modpack, List.of("a.jar"))));
    }

    @Test
    void usesAnInstalledForgeVersion() throws Exception {
        var forge = "26.1.2-forge-60.0.1";
        Files.createDirectories(minecraft.resolve("versions/" + forge));
        Files.writeString(minecraft.resolve("versions/" + forge + "/" + forge + ".json"), "{}");

        var result = installer.install(bundle(modpack(Loader.FORGE, forge), List.of("a.jar")));

        assertEquals(forge, result.versionId());
        assertTrue(Files.exists(result.instanceDirectory().resolve("config/oculus.properties")));
    }
}
