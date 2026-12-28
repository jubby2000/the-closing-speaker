package com.the_closing_speaker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.util.Locale;

/** A round avatar with the first letter of the user's name, for the account button. */
public class LetterAvatar extends Drawable {

    private final Paint circle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint letter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String initial;
    private final int size;

    public LetterAvatar(Context context, @Nullable String name) {
        String n = name == null ? "" : name.trim();
        initial = n.isEmpty() ? "?" : n.substring(0, 1).toUpperCase(Locale.getDefault());
        size = Math.round(30 * context.getResources().getDisplayMetrics().density);
        circle.setColor(MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, 0xFF445E91));
        letter.setColor(MaterialColors.getColor(context,
                com.google.android.material.R.attr.colorOnPrimary, 0xFFFFFFFF));
        letter.setTextAlign(Paint.Align.CENTER);
        letter.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        float r = Math.min(b.width(), b.height()) / 2f;
        canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), r, circle);
        letter.setTextSize(r * 1.1f);
        float y = b.exactCenterY() - (letter.descent() + letter.ascent()) / 2f;
        canvas.drawText(initial, b.exactCenterX(), y, letter);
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
    public void setAlpha(int alpha) {
        circle.setAlpha(alpha);
        letter.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        // The avatar keeps its own colors; menu tinting would turn it into a flat disc.
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
