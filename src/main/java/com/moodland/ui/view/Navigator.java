package com.moodland.ui.view;

/** Lets a screen move the user to another section. */
@FunctionalInterface
public interface Navigator {
    void go(Page page);
}
