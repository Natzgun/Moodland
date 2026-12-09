package com.moodland.ui.view;

import com.moodland.domain.model.ContentItem;
import com.moodland.domain.model.ContentType;
import com.moodland.domain.model.OnlineInfo;
import com.moodland.ui.AppContext;
import com.moodland.ui.support.Async;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Icons for library content: the file's own icon, then Modrinth's, then a Minecraft texture. */
final class ContentIcons {

    /** Icons the official launcher understands, shown with the matching block texture. */
    static final List<String> LAUNCHER_ICONS = List.of("Grass", "Crafting_Table", "Furnace", "Bookshelf", "TNT",
            "Diamond_Block", "Emerald_Block", "Gold_Block", "Redstone_Block", "Glowstone", "Obsidian", "Stone", "Dirt");
    private static final Map<String, String> LAUNCHER_TEXTURES = Map.ofEntries(
            Map.entry("Grass", "grass_block_side"), Map.entry("Crafting_Table", "crafting_table_front"),
            Map.entry("Furnace", "furnace_front"), Map.entry("Bookshelf", "bookshelf"), Map.entry("TNT", "tnt_side"),
            Map.entry("Diamond_Block", "diamond_block"), Map.entry("Emerald_Block", "emerald_block"),
            Map.entry("Gold_Block", "gold_block"), Map.entry("Redstone_Block", "redstone_block"),
            Map.entry("Glowstone", "glowstone"), Map.entry("Obsidian", "obsidian"), Map.entry("Stone", "stone"),
            Map.entry("Dirt", "dirt"));

    private static final Map<String, Optional<Image>> CACHE = new ConcurrentHashMap<>();

    private ContentIcons() {
    }

    static Image typeTexture(AppContext context, ContentType type, int size) {
        return switch (type) {
            case MOD -> context.textures().item("diamond_pickaxe", size);
            case RESOURCE_PACK -> context.textures().item("painting", size);
            case SHADER -> context.textures().item("ender_eye", size);
        };
    }

    static Image launcherIcon(AppContext context, String icon, int size) {
        return context.textures().block(LAUNCHER_TEXTURES.getOrDefault(icon, "grass_block_side"), size);
    }

    /** An image view that starts with the type texture and switches to the real icon when loaded. */
    static ImageView view(AppContext context, ContentItem item, int size) {
        var view = new ImageView(typeTexture(context, item.type(), 32));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(false);
        var key = item.sha1() + item.fileName();
        var cached = CACHE.get(key);
        if (cached != null) {
            cached.ifPresent(image -> show(view, image));
            return view;
        }
        Async.run(() -> context.library().icon(item).map(bytes -> new Image(new ByteArrayInputStream(bytes))).filter(image -> !image.isError()),
                local -> {
                    var resolved = local.or(() -> item.onlineInfo().map(OnlineInfo::iconUrl).filter(url -> !url.isBlank())
                            .map(url -> new Image(url, 96, 96, true, true, true)));
                    CACHE.put(key, resolved);
                    resolved.ifPresent(image -> show(view, image));
                }, _ -> CACHE.put(key, Optional.empty()));
        return view;
    }

    private static void show(ImageView view, Image image) {
        view.setSmooth(image.getWidth() > 32);
        view.setImage(image);
    }
}
