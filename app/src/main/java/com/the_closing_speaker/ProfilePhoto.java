package com.the_closing_speaker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Loads the signed-in user's Google profile picture as a round icon. The picture is kept in the
 * app's cache folder, so it only downloads again when the photo address changes.
 */
public final class ProfilePhoto {

    public interface Callback {
        void onLoaded(Drawable photo);
    }

    private static final String FILE = "profile_photo.png";
    private static final String PREFS = "profile_photo";
    private static final String KEY_URL = "url";

    private ProfilePhoto() {}

    /** Calls back on the main thread with the photo, or not at all if it can't be loaded. */
    public static void load(final Context context, final Uri photoUrl, final int sizePx, final Callback callback) {
        if (photoUrl == null) {
            return;
        }
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Bitmap bitmap = fromCache(app, photoUrl.toString());
            if (bitmap == null) {
                bitmap = download(bigger(photoUrl.toString(), sizePx));
                if (bitmap != null) {
                    save(app, photoUrl.toString(), bitmap);
                }
            }
            if (bitmap == null) {
                return;
            }
            final RoundedBitmapDrawable round = RoundedBitmapDrawableFactory.create(app.getResources(), bitmap);
            round.setCircular(true);
            round.setBounds(0, 0, sizePx, sizePx);
            main.post(() -> callback.onLoaded(new FixedSize(round, sizePx)));
        }).start();
    }

    /** Google photo links end in "=s96-c". Ask for one the size we draw so it stays sharp. */
    private static String bigger(String url, int sizePx) {
        return url.replaceFirst("=s\\d+(-c)?$", "=s" + Math.max(sizePx, 48) + "-c");
    }

    private static Bitmap download(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }
            try (InputStream in = conn.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static Bitmap fromCache(Context context, String url) {
        String saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_URL, null);
        File file = new File(context.getCacheDir(), FILE);
        if (!url.equals(saved) || !file.exists()) {
            return null;
        }
        return BitmapFactory.decodeFile(file.getPath());
    }

    private static void save(Context context, String url, Bitmap bitmap) {
        try (FileOutputStream out = new FileOutputStream(new File(context.getCacheDir(), FILE))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_URL, url).apply();
        } catch (Exception ignored) {
            // No cache this time; it downloads again next launch.
        }
    }

    /** Wraps the photo so the toolbar draws it at icon size and does not tint it. */
    private static final class FixedSize extends android.graphics.drawable.DrawableWrapper {
        private final int size;

        FixedSize(Drawable inner, int size) {
            super(inner);
            this.size = size;
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public void setTintList(android.content.res.ColorStateList tint) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        }
    }
}
