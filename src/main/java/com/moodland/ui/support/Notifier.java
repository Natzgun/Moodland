package com.moodland.ui.support;

/** Short, non-blocking feedback messages. */
public interface Notifier {

    void success(String message);

    void error(String message);

    void info(String message);
}
