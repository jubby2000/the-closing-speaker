package com.the_closing_speaker;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import androidx.cardview.widget.CardView;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.color.MaterialColors;

/**
 * Colors and corner shapes for the letter cards on the topic and author lists, and for the quote
 * cards in the dark theme.
 *
 * A closed card uses a soft version of the theme's primary color. An open card uses a soft version
 * of the theme's tertiary color, so you can see which one is open. On Android 12 and up these come
 * from the wallpaper.
 *
 * In the dark theme the cards keep the hue of that color but use one low, calm lightness.
 */
public final class CardColors {

    private CardColors() {}

    public static boolean isDark(View view) {
        int mode = view.getContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** The card fill. */
    public static int fill(View view, boolean expanded) {
        int source = MaterialColors.getColor(view, expanded
                ? com.google.android.material.R.attr.colorTertiaryContainer
                : com.google.android.material.R.attr.colorPrimaryContainer);
        if (isDark(view)) {
            float[] hsl = new float[3];
            ColorUtils.colorToHSL(source, hsl);
            hsl[1] = Math.max(0.18f, Math.min(0.32f, hsl[1]));
            hsl[2] = expanded ? 0.26f : 0.21f;
            return ColorUtils.HSLToColor(hsl);
        }
        int surface = MaterialColors.getColor(view, com.google.android.material.R.attr.colorSurface);
        return ColorUtils.blendARGB(surface, source, expanded ? 0.85f : 0.6f);
    }

    /** Text and icons on the card fill. */
    public static int onFill(View view, boolean expanded) {
        if (!isDark(view)) {
            return MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurface);
        }
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(fill(view, expanded), hsl);
        hsl[1] = Math.min(0.45f, hsl[1] + 0.1f);
        hsl[2] = 0.90f;
        return ColorUtils.HSLToColor(hsl);
    }

    /** A soft fill for the small pills and chips that sit on a card. */
    public static int overlay(View view, boolean expanded) {
        return ColorUtils.setAlphaComponent(onFill(view, expanded), 0x26);
    }

    public static final int WHOLE = 0;
    public static final int TOP = 1;
    public static final int BOTTOM = 2;

    /** Space between rows in a segmented list. */
    public static final int GAP_DP = 2;
    /** Space around an open row, so it stands apart from the group. */
    public static final int OPEN_GAP_DP = 8;

    private static final int OUTER_DP = 20;
    private static final int INNER_DP = 4;

    /**
     * A row in an M3 Expressive segmented list. The first row has large top corners, the last row
     * has large bottom corners, and rows in between have small corners. An open row is fully
     * rounded. TOP and BOTTOM draw the two halves of an open row (its header and its chips).
     */
    public static GradientDrawable background(View view, int index, int count, int part, boolean expanded) {
        float density = view.getContext().getResources().getDisplayMetrics().density;
        float outer = OUTER_DP * density;
        float inner = INNER_DP * density;
        float top;
        float bottom;
        if (expanded) {
            top = part == BOTTOM ? 0 : outer;
            bottom = part == TOP ? 0 : outer;
        } else {
            top = index == 0 ? outer : inner;
            bottom = index == count - 1 ? outer : inner;
        }
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill(view, expanded));
        drawable.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        return drawable;
    }

    /**
     * In the dark theme, gives a quote card a calm tint from the theme's primary color. The light
     * theme keeps the plain tonal card.
     */
    public static void tintQuoteCard(CardView card, View pill, TextView... texts) {
        if (!isDark(card)) {
            return;
        }
        int on = onFill(card, false);
        card.setCardBackgroundColor(fill(card, false));
        for (TextView text : texts) {
            text.setTextColor(on);
        }
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(99 * card.getResources().getDisplayMetrics().density);
        shape.setColor(overlay(card, false));
        pill.setBackground(shape);
    }
}
