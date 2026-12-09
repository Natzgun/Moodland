package com.moodland.infrastructure.launcher;

import com.moodland.domain.model.Loader;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.port.LauncherInstaller;
import com.moodland.infrastructure.json.Json;
import com.moodland.infrastructure.storage.AtomicFiles;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Exports a modpack as an installation of the official Minecraft launcher: an isolated game
 * folder (mods, packs, shaders, options) plus a profile in {@code launcher_profiles.json}
 * pointing at it, and the loader version if it is missing.
 */
public final class OfficialLauncherInstaller implements LauncherInstaller {

    public static final String PROFILE_PREFIX = "moodland-";
    private static final String JVM_FLAGS = "-XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 "
            + "-XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M";
    private static final String MANAGED_MARKER = ".moodland-managed";

    private final MinecraftDirectory minecraft;
    private final LoaderProfileSource loaderProfiles;
    private final Clock clock;

    public OfficialLauncherInstaller(MinecraftDirectory minecraft, LoaderProfileSource loaderProfiles, Clock clock) {
        this.minecraft = minecraft;
        this.loaderProfiles = loaderProfiles;
        this.clock = clock;
    }

    @Override
    public Result install(Bundle bundle) {
        if (!minecraft.exists()) {
            throw new InstallException("No se encontró la carpeta de Minecraft en " + minecraft.directory()
                    + ". Abre el launcher oficial una vez o configura la ruta en Ajustes.");
        }
        var modpack = bundle.modpack();
        var notes = new ArrayList<String>();
        try {
            var versionId = ensureVersion(modpack, notes);
            var instance = minecraft.instancesDirectory().resolve(modpack.slug());
            Files.createDirectories(instance);
            Files.writeString(instance.resolve(MANAGED_MARKER), modpack.id());
            sync(bundle.mods(), instance.resolve("mods"));
            sync(bundle.resourcePacks(), instance.resolve("resourcepacks"));
            sync(bundle.shader() == null ? List.of() : List.of(bundle.shader()), instance.resolve("shaderpacks"));
            writeOptions(instance, bundle);
            writeShaderConfig(instance, modpack, bundle.shader());
            var profileName = writeProfile(modpack, versionId, instance);
            notes.add("Si el launcher estaba abierto, reinícialo para ver la instalación «" + profileName + "».");
            return new Result(instance, profileName, versionId, notes);
        } catch (IOException e) {
            throw new InstallException("Error al escribir los archivos: " + e.getMessage(), e);
        }
    }

    private String ensureVersion(Modpack modpack, List<String> notes) throws IOException {
        return switch (modpack.loader()) {
            case VANILLA -> modpack.minecraftVersion();
            case FABRIC, QUILT -> ensureLoaderProfile(modpack, notes);
            case FORGE, NEOFORGE -> {
                if (!minecraft.isInstalled(modpack.loaderVersion())) {
                    throw new InstallException("%s se instala con su instalador oficial. Instala %s y vuelve a exportar."
                            .formatted(modpack.loader().displayName(), modpack.loaderVersion().isBlank()
                                    ? modpack.loader().displayName() + " para " + modpack.minecraftVersion()
                                    : modpack.loaderVersion()));
                }
                yield modpack.loaderVersion();
            }
            case UNKNOWN -> throw new InstallException("Elige un loader para el modpack.");
        };
    }

    private String ensureLoaderProfile(Modpack modpack, List<String> notes) throws IOException {
        if (modpack.loaderVersion().isBlank()) {
            throw new InstallException("Elige la versión de " + modpack.loader().displayName() + ".");
        }
        var profile = loaderProfiles.profile(modpack.loader(), modpack.minecraftVersion(), modpack.loaderVersion())
                .orElseThrow(() -> new InstallException("No se pudo obtener %s %s para Minecraft %s."
                        .formatted(modpack.loader().displayName(), modpack.loaderVersion(), modpack.minecraftVersion())));
        var versionId = profile.path("id").asString();
        if (versionId.isBlank() || !versionId.matches("[A-Za-z0-9._+-]+")) {
            throw new InstallException("Perfil de loader inválido.");
        }
        if (!minecraft.isInstalled(versionId)) {
            var directory = Files.createDirectories(minecraft.versionsDirectory().resolve(versionId));
            AtomicFiles.write(directory.resolve(versionId + ".json"), Json.mapper().writeValueAsBytes(profile));
            var jar = directory.resolve(versionId + ".jar");
            if (!Files.exists(jar)) {
                Files.createFile(jar);
            }
            notes.add("Se instaló %s %s en el launcher.".formatted(modpack.loader().displayName(), modpack.loaderVersion()));
        }
        return versionId;
    }

    /** Makes the folder contain exactly the given files (copied, so the launcher works on any OS). */
    private static void sync(List<Path> files, Path folder) throws IOException {
        Files.createDirectories(folder);
        var wanted = files.stream().map(path -> path.getFileName().toString()).collect(Collectors.toSet());
        try (var existing = Files.list(folder)) {
            for (var file : existing.filter(Files::isRegularFile).toList()) {
                if (!wanted.contains(file.getFileName().toString()) && isContentFile(file)) {
                    Files.delete(file);
                }
            }
        }
        for (var source : files) {
            if (!Files.isRegularFile(source)) {
                throw new InstallException("Falta el archivo " + source.getFileName() + " en tu biblioteca.");
            }
            var target = folder.resolve(source.getFileName().toString());
            if (!Files.exists(target) || Files.size(target) != Files.size(source)
                    || Files.getLastModifiedTime(target).compareTo(Files.getLastModifiedTime(source)) < 0) {
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
    }

    private static boolean isContentFile(Path file) {
        var name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return Set.of(".jar", ".zip", ".disabled").stream().anyMatch(name::endsWith);
    }

    private void writeOptions(Path instance, Bundle bundle) throws IOException {
        var target = instance.resolve("options.txt");
        var shared = minecraft.directory().resolve("options.txt");
        var options = OptionsFile.read(Files.exists(target) ? target : shared);
        options.resourcePacks(bundle.resourcePacks().stream().map(path -> path.getFileName().toString()).toList())
                .set("renderDistance", String.valueOf(bundle.modpack().renderDistance()))
                .write(target);
    }

    private static void writeShaderConfig(Path instance, Modpack modpack, Path shader) throws IOException {
        var forgeFamily = modpack.loader() == Loader.FORGE || modpack.loader() == Loader.NEOFORGE;
        var file = instance.resolve("config").resolve(forgeFamily ? "oculus.properties" : "iris.properties");
        var properties = new Properties();
        if (Files.exists(file)) {
            try (var in = Files.newInputStream(file)) {
                properties.load(in);
            }
        }
        properties.setProperty("enableShaders", String.valueOf(shader != null));
        if (shader != null) {
            properties.setProperty("shaderPack", shader.getFileName().toString());
        }
        Files.createDirectories(file.getParent());
        try (var out = Files.newOutputStream(file)) {
            properties.store(out, "Generado por Moodland");
        }
    }

    private String writeProfile(Modpack modpack, String versionId, Path instance) throws IOException {
        var file = minecraft.launcherProfiles();
        ObjectNode root;
        if (Files.exists(file)) {
            Files.copy(file, file.resolveSibling(file.getFileName() + ".moodland-backup"), StandardCopyOption.REPLACE_EXISTING);
            try {
                root = (ObjectNode) Json.mapper().readTree(Files.readString(file));
            } catch (JacksonException | ClassCastException e) {
                throw new InstallException("launcher_profiles.json está dañado; no se modificó.", e);
            }
        } else {
            root = Json.mapper().createObjectNode();
            root.put("version", 3);
            root.putObject("settings");
        }
        var profiles = root.has("profiles") && root.get("profiles").isObject()
                ? (ObjectNode) root.get("profiles")
                : root.putObject("profiles");
        var key = PROFILE_PREFIX + modpack.id();
        var now = clock.instant().toString();
        var profile = profiles.has(key) && profiles.get(key).isObject() ? (ObjectNode) profiles.get(key) : profiles.putObject(key);
        if (!profile.has("created")) {
            profile.put("created", now);
        }
        var name = "Moodland · " + modpack.name();
        profile.put("name", name)
                .put("type", "custom")
                .put("icon", modpack.icon())
                .put("lastVersionId", versionId)
                .put("gameDir", instance.toAbsolutePath().toString())
                .put("javaArgs", "-Xmx" + modpack.memoryMb() + "M " + JVM_FLAGS)
                .put("lastUsed", now);
        try {
            AtomicFiles.write(file, Json.mapper().writeValueAsBytes(root));
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
        return name;
    }
}
