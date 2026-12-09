package com.moodland.ui.view;

import javafx.scene.Node;

/** A screen shown in the main content area. */
public interface View {

    Node root();

    /** Called every time the screen becomes visible. */
    default void onShow() {
    }
}
