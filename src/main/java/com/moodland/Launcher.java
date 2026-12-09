package com.moodland;

import com.moodland.ui.MoodlandApp;
import javafx.application.Application;

/**
 * Entry point of the executable JAR. It does not extend {@link Application} so that JavaFX can
 * run from the classpath of a single fat JAR.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(MoodlandApp.class, args);
    }
}
