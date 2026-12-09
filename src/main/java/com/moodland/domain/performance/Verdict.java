package com.moodland.domain.performance;

public enum Verdict {
    EXCELLENT("Excelente", "Tu equipo lo moverá con total fluidez."),
    GOOD("Bueno", "Se jugará fluido la mayor parte del tiempo."),
    PLAYABLE("Jugable", "Funcionará, pero con caídas de FPS. Baja la distancia de render o el shader."),
    POOR("Insuficiente", "Tu equipo tendrá problemas. Quita shaders, texturas HD o mods pesados.");

    private final String label;
    private final String advice;

    Verdict(String label, String advice) {
        this.label = label;
        this.advice = advice;
    }

    public String label() { return label; }
    public String advice() { return advice; }

    public static Verdict forFps(int averageFps) {
        if (averageFps >= 90) return EXCELLENT;
        if (averageFps >= 60) return GOOD;
        if (averageFps >= 30) return PLAYABLE;
        return POOR;
    }

    public Verdict downgrade() {
        return this == POOR ? POOR : values()[ordinal() + 1];
    }
}
