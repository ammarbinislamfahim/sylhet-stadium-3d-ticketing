package com.sics.desktop.view;

import com.sics.core.stadium.StadiumCamera;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

/**
 * A pane of frosted glass lying on the ground. What shows through it is the blurred copy of exactly the part of the
 * picture behind it, so it moves and changes its light with the picture. The tint on top keeps words readable.
 */
class Glass extends StackPane {

    private final StadiumPictureView ground;
    private final Pane behind = new Pane();
    private final ImageView[] views = {new ImageView(), new ImageView(), new ImageView()};
    private final Rectangle clip = new Rectangle();
    private double lastX = Double.NaN;
    private double lastY;
    private double lastW;
    private double lastH;

    Glass(StadiumPictureView ground, double corner, Node... content) {
        this.ground = ground;
        Region shadow = new Region();
        shadow.getStyleClass().add("glass-shadow");
        shadow.setStyle("-fx-background-radius: " + corner + "px;");
        shadow.setMouseTransparent(true);
        behind.getStyleClass().add("glass-behind");
        behind.setMouseTransparent(true);
        behind.setMinSize(0, 0);
        behind.setPrefSize(0, 0);
        clip.setArcWidth(corner * 2);
        clip.setArcHeight(corner * 2);
        behind.setClip(clip);
        for (ImageView v : views) v.setManaged(false);
        behind.getChildren().addAll(views);
        Region tint = new Region();
        tint.getStyleClass().add("glass-tint");
        tint.setStyle("-fx-background-radius: " + corner + "px; -fx-border-radius: " + corner + "px;");
        tint.setMouseTransparent(true);
        getStyleClass().add("glass");
        getChildren().addAll(shadow, behind, tint);
        getChildren().addAll(content);
        ground.add(this);
    }

    /** Lines the blurred picture up with the sharp one. Cheap when nothing moved. */
    void follow(boolean pictureMoved) {
        if (getScene() == null || !shown() || getWidth() <= 0) return;
        Point2D at = localToScene(0, 0);
        if (!pictureMoved && at.getX() == lastX && at.getY() == lastY && getWidth() == lastW && getHeight() == lastH) return;
        lastX = at.getX();
        lastY = at.getY();
        lastW = getWidth();
        lastH = getHeight();
        clip.setWidth(lastW);
        clip.setHeight(lastH);
        StadiumCamera.Layer[] layers = ground.shownLayers();
        for (int i = 0; i < views.length; i++) {
            boolean on = i < layers.length && layers[i].getOpacity() > 0.01;
            views[i].setVisible(on);
            if (!on) continue;
            Image soft = ground.getPictures().soft(layers[i].getShot(), ground.isDark());
            if (views[i].getImage() != soft) views[i].setImage(soft);
            double[] r = ground.place(layers[i]);
            views[i].setX(r[0] - lastX);
            views[i].setY(r[1] - lastY);
            views[i].setFitWidth(r[2]);
            views[i].setFitHeight(r[3]);
            views[i].setOpacity(layers[i].getOpacity());
        }
    }

    private boolean shown() {
        for (Node n = this; n != null; n = n.getParent()) if (!n.isVisible()) return false;
        return true;
    }
}
