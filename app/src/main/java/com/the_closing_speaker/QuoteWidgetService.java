package com.the_closing_speaker;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

/**
 * Feeds the widget's quote text into a one-item list. Home screen widgets cannot hold a
 * scroll view, but a list scrolls, so long quotes can be read to the end.
 */
public class QuoteWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    private static class Factory implements RemoteViewsFactory {

        private final Context context;
        private CharSequence text = "";

        Factory(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {
        }

        @Override
        public void onDataSetChanged() {
            SharedPreferences prefs = context.getSharedPreferences(QuoteWidget.PREFS, Context.MODE_PRIVATE);
            long id = prefs.getLong(QuoteWidget.PREF_QUOTE_ID, -1);
            QuoteStore.WidgetQuote quote = id < 0 ? null : new QuoteStore(context).widgetQuote(id);
            text = quote == null ? "" : QuoteText.fromHtml(quote.html);
        }

        @Override
        public void onDestroy() {
        }

        @Override
        public int getCount() {
            return text.length() == 0 ? 0 : 1;
        }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.quote_widget_item);
            views.setTextViewText(R.id.widget_item_text, text);
            views.setOnClickFillInIntent(R.id.widget_item_text, new Intent());
            return views;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
