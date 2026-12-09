package com.moodland.ui.view;

import com.moodland.domain.auth.Account;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.util.Locale;

/** Player head from mc-heads.net (public skin renderer), or the initial as fallback. */
final class Avatars {

    private Avatars() {
    }

    static Node of(Account account, int size) {
        var initial = new Label(account.displayName().substring(0, 1).toUpperCase(Locale.ROOT));
        initial.getStyleClass().add("avatar-initial");
        var holder = new StackPane(initial);
        holder.getStyleClass().add("avatar");
        holder.setPrefSize(size, size);
        holder.setMaxSize(size, size);
        holder.setAlignment(Pos.CENTER);
        if (!account.minecraftName().isBlank()) {
            var image = new Image("https://mc-heads.net/avatar/" + account.minecraftName() + "/" + size * 2, true);
            var view = new ImageView(image);
            view.setFitWidth(size);
            view.setFitHeight(size);
            var clip = new Rectangle(size, size);
            clip.setArcWidth(10);
            clip.setArcHeight(10);
            view.setClip(clip);
            image.progressProperty().addListener((_, _, progress) -> {
                if (progress.doubleValue() >= 1 && !image.isError()) {
                    holder.getChildren().setAll(view);
                }
            });
        }
        return holder;
    }
}
