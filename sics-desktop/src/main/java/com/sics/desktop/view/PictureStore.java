package com.sics.desktop.view;

import com.sics.core.stadium.StadiumShot;
import com.sics.core.stadium.StadiumShots;
import javafx.scene.image.Image;

import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Loads the pictures of the ground in the background and keeps the ones used last. */
final class PictureStore {

    private static final int KEPT = 40;
    private static final int AHEAD = 12;

    private final Map<String, Image> images = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Image> eldest) {
            return size() > KEPT;
        }
    };
    private final Map<String, Image> small = new LinkedHashMap<>();

    /** The picture, which may still be loading; null when there is no such file. */
    Image get(StadiumShot shot, boolean underLights) {
        return images.computeIfAbsent(shot.picture(underLights), path -> {
            URL url = PictureStore.class.getResource(path);
            return url == null ? null : new Image(url.toExternalForm(), true);
        });
    }

    boolean ready(StadiumShot shot, boolean underLights) {
        Image image = get(shot, underLights);
        return image != null && image.getProgress() >= 1.0 && !image.isError();
    }

    /** The blurred copy; read at once, being a few kilobytes. */
    Image soft(StadiumShot shot, boolean underLights) {
        return small.computeIfAbsent(shot.softPicture(underLights), path -> {
            URL url = PictureStore.class.getResource(path);
            return url == null ? null : new Image(url.toExternalForm());
        });
    }

    /** A small copy for lists and cards. */
    Image small(StadiumShot shot, boolean underLights, double width) {
        return small.computeIfAbsent(shot.picture(underLights) + "@" + (int) width, key -> {
            URL url = PictureStore.class.getResource(shot.picture(underLights));
            return url == null ? null : new Image(url.toExternalForm(), width, 0, true, true, true);
        });
    }

    /**
     * Asks for one more of the views on either side, nearest first, so that turning the ground does not wait.
     * Called on every frame; it stays out of the way while anything else is loading.
     */
    void loadAhead(int around, boolean underLights) {
        for (Image image : images.values()) {
            if (image != null && image.getProgress() < 1.0) return;
        }
        List<StadiumShot> ring = StadiumShots.ring();
        for (int d = 1; d <= AHEAD; d++) {
            for (int side : new int[]{d, -d}) {
                StadiumShot shot = ring.get(Math.floorMod(around + side, ring.size()));
                if (images.containsKey(shot.picture(underLights))) continue;
                get(shot, underLights);
                return;
            }
        }
    }
}
