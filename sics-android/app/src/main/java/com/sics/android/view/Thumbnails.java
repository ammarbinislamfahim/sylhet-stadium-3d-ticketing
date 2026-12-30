package com.sics.android.view;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;

import com.sics.core.stadium.StadiumShot;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small copies of the pictures for lists and cards. */
final class Thumbnails {

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Map<String, Bitmap> kept = new ConcurrentHashMap<>();

    /** Shows the picture at one over {@code smaller} of its size as soon as it is read. */
    void into(ImageView view, StadiumShot shot, boolean underLights, int smaller) {
        if (shot == null) return;
        String path = shot.picture(underLights);
        String key = path + smaller;
        Bitmap ready = kept.get(key);
        view.setImageBitmap(ready);
        if (ready != null) return;
        loader.execute(() -> {
            BitmapFactory.Options how = new BitmapFactory.Options();
            how.inSampleSize = smaller;
            try (InputStream in = Thumbnails.class.getResourceAsStream(path)) {
                Bitmap made = in == null ? null : BitmapFactory.decodeStream(in, null, how);
                if (made == null) return;
                if (smaller > 2) kept.put(key, made);
                view.post(() -> view.setImageBitmap(made));
            } catch (IOException ignored) {
                // The row stays readable without its picture
            }
        });
    }

    void close() { loader.shutdownNow(); }
}
