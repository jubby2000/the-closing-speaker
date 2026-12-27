package com.the_closing_speaker;

import android.app.Application;

import com.google.android.material.color.DynamicColors;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // On Android 12 and up, take the colors from the wallpaper.
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
