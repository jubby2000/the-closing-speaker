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

    /**
     * A rounded card. TOP and BOTTOM draw half of a card that is split in two list items.
     * The corners alternate between large and small from one card to the next.
     */
    public static GradientDrawable background(View view, int shapeIndex, int part, boolean expanded) {
        Context context = view.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        float big = 36 * density;
        float small = 12 * density;
        boolean even = shapeIndex % 2 == 0;
        float topLeft = even ? big : small;
        float topRight = even ? small : big;
        float bottomRight = even ? big : small;
        float bottomLeft = even ? small : big;
        if (part == TOP) {
            bottomRight = 0;
            bottomLeft = 0;
        } else if (part == BOTTOM) {
            topLeft = 0;
            topRight = 0;
        }
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill(view, expanded));
        drawable.setCornerRadii(new float[]{topLeft, topLeft, topRight, topRight,
                bottomRight, bottomRight, bottomLeft, bottomLeft});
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
