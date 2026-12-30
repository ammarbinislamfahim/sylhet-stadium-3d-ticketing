package com.sics.desktop.view;

import com.sics.core.stadium.CloudShade;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/** Soft shadows of clouds passing over the ground, so that a daytime picture is not frozen. */
final class CloudShadows extends Pane {

    private static final double SPEED = 11.0;
    private static final Image SHADE = shade();
    private final ImageView a = new ImageView(SHADE);
    private final ImageView b = new ImageView(SHADE);
    private double offset;

    CloudShadows() {
        setMouseTransparent(true);
        setManaged(false);
        getChildren().addAll(a, b);
    }

    void drift(double seconds) {
        if (!isVisible() || getWidth() <= 0) return;
        double w = Math.max(getWidth(), getHeight()) * 1.4;
        offset = (offset + seconds * SPEED) % w;
        for (ImageView v : new ImageView[]{a, b}) {
            v.setFitWidth(w + 1);
            v.setFitHeight(w * 0.7);
            v.setY((getHeight() - w * 0.7) / 2.0);
        }
        a.setX(offset - w);
        b.setX(offset);
    }

    private static Image shade() {
        double[] dark = CloudShade.pattern();
        WritableImage image = new WritableImage(CloudShade.SIZE, CloudShade.SIZE);
        PixelWriter out = image.getPixelWriter();
        for (int i = 0; i < dark.length; i++) {
            out.setColor(i % CloudShade.SIZE, i / CloudShade.SIZE, Color.color(0.02, 0.05, 0.10, dark[i]));
        }
        return image;
    }
}
