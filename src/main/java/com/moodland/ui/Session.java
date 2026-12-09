package com.moodland.ui;

import com.moodland.application.ModpackService;
import com.moodland.domain.auth.Account;
import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.Modpack;
import com.moodland.domain.performance.HardwareProfile;
import com.moodland.ui.support.Async;
import com.moodland.ui.support.Notifier;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.stage.Screen;

/** Observable state shared by every screen while a user is signed in. */
public final class Session {

    private final AppContext context;
    private final ModpackService modpackService;
    private final ObjectProperty<Account> account;
    private final ObservableList<ContentItem> library = FXCollections.observableArrayList();
    private final ObservableList<Modpack> modpacks = FXCollections.observableArrayList();
    private final ObjectProperty<HardwareProfile> hardware = new SimpleObjectProperty<>();
    private final BooleanProperty online = new SimpleBooleanProperty(false);
    private final BooleanProperty loadingLibrary = new SimpleBooleanProperty(false);
    private Notifier notifier;

    public Session(AppContext context, Account account) {
        this.context = context;
        this.account = new SimpleObjectProperty<>(account);
        this.modpackService = context.modpacksFor(account);
    }

    /** Loads library, modpacks and hardware in the background. */
    public void start(Notifier notifier) {
        this.notifier = notifier;
        reloadModpacks();
        reloadLibrary(true);
        var bounds = Screen.getPrimary().getBounds();
        var scale = Screen.getPrimary().getOutputScaleX();
        Async.run(() -> context.hardware().detect((int) (bounds.getWidth() * scale), (int) (bounds.getHeight() * scale)),
                hardware::set, notifier::error);
    }

    public void reloadLibrary(boolean withOnlineInfo) {
        if (!library.isEmpty() || !withOnlineInfo) {
            library.setAll(context.library().items());
        }
        loadingLibrary.set(true);
        Async.run(() -> context.library().refresh(withOnlineInfo), items -> {
            library.setAll(items);
            online.set(context.library().isOnline());
            loadingLibrary.set(false);
        }, message -> {
            loadingLibrary.set(false);
            notifier.error(message);
        });
    }

    public void reloadModpacks() {
        modpacks.setAll(modpackService.list());
    }

    public long count(ContentType type) {
        return library.stream().filter(item -> item.type() == type).count();
    }

    public AppContext context() { return context; }
    public ModpackService modpackService() { return modpackService; }
    public ObjectProperty<Account> account() { return account; }
    public ObservableList<ContentItem> library() { return library; }
    public ObservableList<Modpack> modpacks() { return modpacks; }
    public ObjectProperty<HardwareProfile> hardware() { return hardware; }
    public BooleanProperty online() { return online; }
    public BooleanProperty loadingLibrary() { return loadingLibrary; }
    public Notifier notifier() { return notifier; }
}
