package com.the_closing_speaker;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import com.google.android.material.color.MaterialColors;

/**
 * Colors and corner shapes for the letter cards on the topic and author lists, and for the quote
 * cards. Each card takes the next color in a short cycle, and the corners alternate between large
 * and small.
 *
 * In the light theme the cards use the theme's container colors. In the dark theme those colors are
 * uneven (some bright, some dark), so the dark cards keep each color's hue but use one low, calm
 * lightness. That keeps the color and drops the glare.
 */
public final class CardColors {

    private static final int[] CONTAINER = {
            com.google.android.material.R.attr.colorPrimaryContainer,
            com.google.android.material.R.attr.colorTertiaryContainer,
            com.google.android.material.R.attr.colorSecondaryContainer};
    private static final int[] ON_CONTAINER = {
            com.google.android.material.R.attr.colorOnPrimaryContainer,
            com.google.android.material.R.attr.colorOnTertiaryContainer,
            com.google.android.material.R.attr.colorOnSecondaryContainer};

    private CardColors() {}

    public static boolean isDark(View view) {
        int mode = view.getContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** The card fill. */
    public static int container(View view, int index) {
        int source = MaterialColors.getColor(view, CONTAINER[index % CONTAINER.length]);
        if (!isDark(view)) {
            return source;
        }
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(source, hsl);
        if (index % CONTAINER.length == 2) {
            // The primary and secondary colors are close in hue, so turn the third card's hue
            // to give the dark list one more color.
            ColorUtils.colorToHSL(MaterialColors.getColor(view, CONTAINER[0]), hsl);
            hsl[0] = (hsl[0] + 310f) % 360f;
        }
        hsl[1] = Math.max(0.20f, Math.min(0.38f, hsl[1]));
        hsl[2] = 0.23f;
        return ColorUtils.HSLToColor(hsl);
    }

    /** Text and icons on the card fill. */
    public static int onContainer(View view, int index) {
        if (!isDark(view)) {
            return MaterialColors.getColor(view, ON_CONTAINER[index % ON_CONTAINER.length]);
        }
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(container(view, index), hsl);
        hsl[1] = Math.min(0.45f, hsl[1] + 0.1f);
        hsl[2] = 0.90f;
        return ColorUtils.HSLToColor(hsl);
    }

    /** A soft fill for the small pills and chips that sit on a card. */
    public static int overlay(View view, int index) {
        int on = onContainer(view, index);
        return ColorUtils.setAlphaComponent(on, 0x26);
    }

    public static final int WHOLE = 0;
    public static final int TOP = 1;
    public static final int BOTTOM = 2;

    /** A rounded card. TOP and BOTTOM draw half of a card that is split in two list items. */
    public static GradientDrawable background(View view, int index, int part) {
        Context context = view.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        float big = 36 * density;
        float small = 12 * density;
        boolean even = index % 2 == 0;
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
        drawable.setColor(container(view, index));
        drawable.setCornerRadii(new float[]{topLeft, topLeft, topRight, topRight,
                bottomRight, bottomRight, bottomLeft, bottomLeft});
        return drawable;
    }

    /**
     * In the dark theme, gives a quote card its own calm color. The light theme keeps the plain
     * tonal card.
     */
    public static void tintQuoteCard(androidx.cardview.widget.CardView card, int index, View pill,
                                     android.widget.TextView... texts) {
        if (!isDark(card)) {
            return;
        }
        int on = onContainer(card, index);
        card.setCardBackgroundColor(container(card, index));
        for (android.widget.TextView text : texts) {
            text.setTextColor(on);
        }
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(99 * card.getResources().getDisplayMetrics().density);
        shape.setColor(overlay(card, index));
        pill.setBackground(shape);
    }
}
