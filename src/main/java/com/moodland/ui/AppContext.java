package com.moodland.ui;

import com.moodland.application.CatalogService;
import com.moodland.application.GameVersionService;
import com.moodland.application.HardwareService;
import com.moodland.application.LibraryService;
import com.moodland.application.ModpackService;
import com.moodland.domain.auth.Account;
import com.moodland.domain.auth.AuthService;
import com.moodland.domain.compatibility.CompatibilityChecker;
import com.moodland.domain.performance.FpsEstimator;
import com.moodland.domain.port.ProfileLookup;
import com.moodland.infrastructure.api.HttpLoaderProfileSource;
import com.moodland.infrastructure.api.ModrinthClient;
import com.moodland.infrastructure.api.MojangProfileLookup;
import com.moodland.infrastructure.api.PublicGameVersionCatalog;
import com.moodland.infrastructure.cache.DiskCache;
import com.moodland.infrastructure.http.HttpJsonClient;
import com.moodland.infrastructure.launcher.MinecraftDirectory;
import com.moodland.infrastructure.launcher.OfficialLauncherInstaller;
import com.moodland.infrastructure.scan.FileSystemContentLibrary;
import com.moodland.infrastructure.security.Pbkdf2PasswordHasher;
import com.moodland.infrastructure.storage.AppPaths;
import com.moodland.infrastructure.storage.JsonAccountRepository;
import com.moodland.infrastructure.storage.JsonModpackRepository;
import com.moodland.infrastructure.storage.SettingsStore;
import com.moodland.infrastructure.system.OshiHardwareProbe;
import com.moodland.ui.support.Textures;
import javafx.application.HostServices;

import java.nio.file.Path;
import java.time.Clock;

/** Composition root: the only place that knows concrete implementations. */
public final class AppContext {

    private final AppPaths paths;
    private final SettingsStore settings;
    private final DiskCache cache;
    private final MinecraftDirectory minecraft;
    private final LibraryService library;
    private final GameVersionService versions;
    private final CatalogService catalog;
    private final HardwareService hardware;
    private final AuthService auth;
    private final ProfileLookup profiles;
    private final OfficialLauncherInstaller installer;
    private final Textures textures;
    private final HostServices hostServices;
    private final Clock clock = Clock.systemDefaultZone();

    private AppContext(HostServices hostServices) {
        this.hostServices = hostServices;
        paths = AppPaths.detect();
        settings = new SettingsStore(paths.settings());
        cache = new DiskCache(paths.cache(), clock);
        var http = new HttpJsonClient();
        minecraft = new MinecraftDirectory(this::minecraftPath);
        var modrinth = new ModrinthClient(http, cache);
        library = new LibraryService(FileSystemContentLibrary.withDefaultReaders(paths.library(), cache), modrinth, minecraft);
        versions = new GameVersionService(new PublicGameVersionCatalog(http, cache), minecraft);
        catalog = new CatalogService(modrinth, library);
        hardware = new HardwareService(new OshiHardwareProbe());
        auth = new AuthService(new JsonAccountRepository(paths.accounts()), new Pbkdf2PasswordHasher(), clock);
        profiles = new MojangProfileLookup(http, cache);
        installer = new OfficialLauncherInstaller(minecraft, new HttpLoaderProfileSource(http), clock);
        textures = new Textures(minecraft);
    }

    public static AppContext create(HostServices hostServices) {
        return new AppContext(hostServices);
    }

    /** Modpacks are private to each Moodland account. */
    public ModpackService modpacksFor(Account account) {
        return new ModpackService(new JsonModpackRepository(paths.modpacks(account.username())), library,
                CompatibilityChecker.withDefaultRules(), new FpsEstimator(), minecraft, installer, clock);
    }

    private Path minecraftPath() {
        var configured = settings.get().minecraftDirectory();
        return configured == null || configured.isBlank() ? MinecraftDirectory.defaultLocation() : Path.of(configured);
    }

    /** Opens a folder or web page with the operating system. */
    public void open(String uriOrPath) {
        hostServices.showDocument(uriOrPath.startsWith("http") ? uriOrPath : Path.of(uriOrPath).toUri().toString());
    }

    public AppPaths paths() { return paths; }
    public SettingsStore settings() { return settings; }
    public DiskCache cache() { return cache; }
    public MinecraftDirectory minecraft() { return minecraft; }
    public LibraryService library() { return library; }
    public GameVersionService versions() { return versions; }
    public CatalogService catalog() { return catalog; }
    public HardwareService hardware() { return hardware; }
    public AuthService auth() { return auth; }
    public ProfileLookup profiles() { return profiles; }
    public Textures textures() { return textures; }
}
