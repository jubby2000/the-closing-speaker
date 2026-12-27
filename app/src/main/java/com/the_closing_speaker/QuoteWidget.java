package com.the_closing_speaker;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.Random;

/**
 * Home screen widget with a quote of the day. The quote changes once a day, and the arrow
 * button picks another one. Long quotes scroll inside the widget.
 */
public class QuoteWidget extends AppWidgetProvider {

    private static final String LOG_TAG = QuoteWidget.class.getSimpleName();
    public static final String REFRESH_QUOTE_ACTION = "com.the_closing_speaker.REFRESH_QUOTE";

    static final String PREFS = "quote_widget";
    static final String PREF_QUOTE_ID = "quote_id";
    private static final String PREF_DAY = "day";
    private static final int MAX_QUOTE_CHARS = 500;

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        render(context, appWidgetManager, appWidgetIds, false, goAsync());
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (REFRESH_QUOTE_ACTION.equals(intent.getAction())) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, QuoteWidget.class));
            render(context, manager, ids, true, goAsync());
        } else {
            super.onReceive(context, intent);
        }
    }

    private static void render(final Context context, final AppWidgetManager manager, final int[] ids,
                               final boolean forceNew, final PendingResult result) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    QuoteStore.WidgetQuote quote = pickQuote(app, forceNew);
                    if (quote != null) {
                        manager.updateAppWidget(ids, buildViews(app, quote));
                        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_quote_list);
                    }
                } catch (RuntimeException e) {
                    Log.e(LOG_TAG, "Could not update the widget", e);
                } finally {
                    if (result != null) {
                        result.finish();
                    }
                }
            }
        }).start();
    }

    /** The saved quote for today, or a new one on a new day or when the user asks for one. */
    private static QuoteStore.WidgetQuote pickQuote(Context context, boolean forceNew) {
        QuoteStore store = new QuoteStore(context);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
        long id = prefs.getLong(PREF_QUOTE_ID, -1);
        int savedDay = prefs.getInt(PREF_DAY, -1);

        if (forceNew || id < 0 || savedDay != today) {
            long[] ids = store.shortQuoteIds(MAX_QUOTE_CHARS);
            if (ids.length == 0) {
                return null;
            }
            if (forceNew) {
                id = ids[new Random().nextInt(ids.length)];
            } else {
                id = ids[(int) (Math.abs(today * 2654435761L) % ids.length)];
            }
            prefs.edit().putLong(PREF_QUOTE_ID, id).putInt(PREF_DAY, today).apply();
        }
        return store.widgetQuote(id);
    }

    private static RemoteViews buildViews(Context context, QuoteStore.WidgetQuote quote) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.quote_widget);
        views.setRemoteAdapter(R.id.widget_quote_list, new Intent(context, QuoteWidgetService.class));
        views.setTextViewText(R.id.widget_author, "\u2014 " + quote.author);
        views.setTextViewText(R.id.widget_reference, quote.reference);

        Intent refresh = new Intent(context, QuoteWidget.class).setAction(REFRESH_QUOTE_ACTION);
        views.setOnClickPendingIntent(R.id.widget_refresh, PendingIntent.getBroadcast(context, 0, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        Intent open = new Intent(context, FirebaseLoginActivity.class);
        // Taps on the quote list use this template, and the list items fill it in.
        views.setPendingIntentTemplate(R.id.widget_quote_list, PendingIntent.getActivity(context, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return views;
    }
}
