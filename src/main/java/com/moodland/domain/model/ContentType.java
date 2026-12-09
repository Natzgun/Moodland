package com.moodland.domain.model;

/** The three kinds of content Moodland manages. */
public enum ContentType {
    MOD("Mod", "Mods", "mods", "mod"),
    RESOURCE_PACK("Pack de texturas", "Texturas", "resourcepacks", "resourcepack"),
    SHADER("Shader", "Shaders", "shaderpacks", "shader");

    private final String displayName;
    private final String pluralName;
    private final String folderName;
    private final String modrinthType;

    ContentType(String displayName, String pluralName, String folderName, String modrinthType) {
        this.displayName = displayName;
        this.pluralName = pluralName;
        this.folderName = folderName;
        this.modrinthType = modrinthType;
    }

    public String displayName() { return displayName; }
    public String pluralName() { return pluralName; }
    /** Folder used by Minecraft (and by the Moodland library) for this content. */
    public String folderName() { return folderName; }
    public String modrinthType() { return modrinthType; }
}
