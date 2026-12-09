package com.moodland.ui.view;

/** Main sections of the app, with the Minecraft texture used as their icon. */
public enum Page {
    HOME("Inicio", "block/grass_block_side"),
    LIBRARY("Biblioteca", "block/bookshelf"),
    MODPACKS("Modpacks", "block/crafting_table_front"),
    EXPLORE("Explorar", "item/compass_00"),
    PERFORMANCE("Rendimiento", "item/redstone"),
    SETTINGS("Ajustes", "item/clock_00");

    private final String title;
    private final String texture;

    Page(String title, String texture) {
        this.title = title;
        this.texture = texture;
    }

    public String title() { return title; }
    public String texture() { return texture; }
}
