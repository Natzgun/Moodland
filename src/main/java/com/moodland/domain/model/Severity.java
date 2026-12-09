package com.moodland.domain.model;

public enum Severity {
    ERROR("Error"),
    WARNING("Advertencia"),
    INFO("Sugerencia");

    private final String label;

    Severity(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
