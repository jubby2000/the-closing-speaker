package com.the_closing_speaker;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reads quotes from the local database (quotes_clean.db). Every method does disk work,
 * so call them from a background thread.
 */
public class QuoteStore {

    /** Author as shown in the A-to-Z list: the group name, or "Last, First". */
    private static final String AUTHOR_KEY_SQL =
            "COALESCE(NULLIF(\"Author Group Name\", ''), \"Author Last Name\" || ', ' || \"Author First Name\")";

    public static class Row {
        public long id;
        public String topic;
        public String authorKey;
        public String author;
        public String quote;      // HTML
        public String reference;
    }

    public static class Ranked {
        public String label;
        public String detail;
        public long count;
    }

    private final ExternalDbOpenHelper helper;
    private final Context app;

    public QuoteStore(Context context) {
        app = context.getApplicationContext();
        helper = new ExternalDbOpenHelper(app);
    }

    /** Tells screens that load quotes (such as Favorites) to reload. */
    private void notifyQuotesChanged() {
        app.getContentResolver().notifyChange(ExternalDbContract.QuoteEntry.CONTENT_URI, null);
    }

    private SQLiteDatabase db() {
        return helper.openDataBase();
    }

    public TreeSet<String> topics() {
        return stringSet("SELECT DISTINCT Topic FROM quotes");
    }

    public TreeSet<String> authorKeys() {
        return stringSet("SELECT DISTINCT " + AUTHOR_KEY_SQL + " FROM quotes");
    }

    private TreeSet<String> stringSet(String sql) {
        return stringSet(sql, null);
    }

    private TreeSet<String> stringSet(String sql, String[] args) {
        TreeSet<String> out = new TreeSet<>();
        Cursor c = db().rawQuery(sql, args);
        try {
            while (c.moveToNext()) {
                String s = c.getString(0);
                if (s != null && !s.trim().isEmpty()) {
                    out.add(s);
                }
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** Quotes whose topic, or author key, equals the given text. */
    public List<Row> rowsFor(String topicOrAuthor) {
        List<Row> out = new ArrayList<>();
        if (topicOrAuthor == null) {
            return out;
        }
        String sql = "SELECT _id, Topic, " + AUTHOR_KEY_SQL + ", \"Author Group Name\", "
                + "\"Author First Name\", \"Author Last Name\", Quote, Reference, Date, \"Page Number\" "
                + "FROM quotes WHERE Topic = ? OR " + AUTHOR_KEY_SQL + " = ? ORDER BY _id";
        Cursor c = db().rawQuery(sql, new String[]{topicOrAuthor, topicOrAuthor});
        try {
            while (c.moveToNext()) {
                Row r = new Row();
                r.id = c.getLong(0);
                r.topic = c.getString(1);
                r.authorKey = c.getString(2);
                String group = c.getString(3);
                if (has(group)) {
                    r.author = group;
                } else {
                    r.author = c.getString(4) + " " + c.getString(5);
                }
                r.quote = c.getString(6);
                r.reference = fullReference(c.getString(7), c.getString(8), c.getString(9));
                out.add(r);
            }
        } finally {
            c.close();
        }
        return out;
    }

    /** One quote found by search. {@code plain} is the quote with no formatting. */
    public static class Hit {
        public Row row;
        public String plain;
        public boolean favorite;
    }

    /** What a search found: matching topics, authors and quotes. */
    public static class SearchResult {
        public final List<String> topics = new ArrayList<>();
        public final List<String> authors = new ArrayList<>();
        public final List<Hit> quotes = new ArrayList<>();
        public int quoteCount;
    }

    /** Finds topics, authors and quote text that contain the query, ignoring case. */
    public SearchResult search(String query, int maxQuotes) {
        SearchResult out = new SearchResult();
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return out;
        }
        String like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        String[] arg = {like};
        out.topics.addAll(stringSet("SELECT DISTINCT Topic FROM quotes WHERE Topic LIKE ? ESCAPE '\\'", arg));
        out.authors.addAll(stringSet("SELECT DISTINCT " + AUTHOR_KEY_SQL + " FROM quotes WHERE "
                + AUTHOR_KEY_SQL + " LIKE ? ESCAPE '\\' OR (\"Author First Name\" || ' ' || \"Author Last Name\") LIKE ? ESCAPE '\\'",
                new String[]{like, like}));

        Cursor count = db().rawQuery("SELECT COUNT(*) FROM quotes WHERE QuotePlain LIKE ? ESCAPE '\\'", arg);
        try {
            out.quoteCount = count.moveToFirst() ? count.getInt(0) : 0;
        } finally {
            count.close();
        }

        String sql = "SELECT _id, Topic, " + AUTHOR_KEY_SQL + ", \"Author Group Name\", "
                + "\"Author First Name\", \"Author Last Name\", Quote, Reference, Date, \"Page Number\", "
                + "QuotePlain, Favorite FROM quotes WHERE QuotePlain LIKE ? ESCAPE '\\' ORDER BY _id LIMIT "
                + Math.max(0, maxQuotes);
        Cursor c = db().rawQuery(sql, arg);
        try {
            while (c.moveToNext()) {
                Row r = new Row();
                r.id = c.getLong(0);
                r.topic = c.getString(1);
                r.authorKey = c.getString(2);
                String group = c.getString(3);
                r.author = has(group) ? group : c.getString(4) + " " + c.getString(5);
                r.quote = c.getString(6);
                r.reference = fullReference(c.getString(7), c.getString(8), c.getString(9));
                Hit hit = new Hit();
                hit.row = r;
                hit.plain = c.getString(10);
                hit.favorite = "true".equalsIgnoreCase(c.getString(11));
                out.quotes.add(hit);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private static boolean has(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String fullReference(String reference, String date, String page) {
        StringBuilder sb = new StringBuilder(reference == null ? "" : reference);
        if (has(date)) {
            sb.append(", ").append(date);
        }
        if (has(page)) {
            sb.append(", ").append(page);
        }
        return sb.toString();
    }

    public static class WidgetQuote {
        public long id;
        public String html;
        public String author;
        public String reference;
    }

    /** Ids of quotes short enough to fit on the home screen widget. */
    public long[] shortQuoteIds(int maxChars) {
        Cursor c = db().rawQuery("SELECT _id FROM quotes WHERE length(QuotePlain) BETWEEN 40 AND ? ORDER BY _id",
                new String[]{String.valueOf(maxChars)});
        try {
            long[] ids = new long[c.getCount()];
            int i = 0;
            while (c.moveToNext()) {
                ids[i++] = c.getLong(0);
            }
            return ids;
        } finally {
            c.close();
        }
    }

    public WidgetQuote widgetQuote(long id) {
        Cursor c = db().rawQuery("SELECT Quote, \"Author Group Name\", \"Author First Name\", "
                + "\"Author Last Name\", Reference, Date, \"Page Number\" FROM quotes WHERE _id = ?",
                new String[]{String.valueOf(id)});
        try {
            if (!c.moveToFirst()) {
                return null;
            }
            WidgetQuote q = new WidgetQuote();
            q.id = id;
            q.html = c.getString(0);
            q.author = has(c.getString(1)) ? c.getString(1) : c.getString(2) + " " + c.getString(3);
            q.reference = fullReference(c.getString(4), c.getString(5), c.getString(6));
            return q;
        } finally {
            c.close();
        }
    }

    /** One quote by id, with its liked state, or null if it is not in the database. */
    public Hit quote(long id) {
        Cursor c = db().rawQuery("SELECT _id, Topic, " + AUTHOR_KEY_SQL + ", \"Author Group Name\", "
                + "\"Author First Name\", \"Author Last Name\", Quote, Reference, Date, \"Page Number\", "
                + "QuotePlain, Favorite FROM quotes WHERE _id = ?", new String[]{String.valueOf(id)});
        try {
            if (!c.moveToFirst()) {
                return null;
            }
            Row r = new Row();
            r.id = c.getLong(0);
            r.topic = c.getString(1);
            r.authorKey = c.getString(2);
            r.author = has(c.getString(3)) ? c.getString(3) : c.getString(4) + " " + c.getString(5);
            r.quote = c.getString(6);
            r.reference = fullReference(c.getString(7), c.getString(8), c.getString(9));
            Hit hit = new Hit();
            hit.row = r;
            hit.plain = c.getString(10);
            hit.favorite = "true".equalsIgnoreCase(c.getString(11));
            return hit;
        } finally {
            c.close();
        }
    }

    /** Makes the local Favorite column match the signed-in user's likes. */
    public void applyLikes(Set<Long> likedIds) {
        SQLiteDatabase d = db();
        d.beginTransaction();
        try {
            d.execSQL("UPDATE quotes SET Favorite = 'false'");
            for (Long id : likedIds) {
                d.execSQL("UPDATE quotes SET Favorite = 'true' WHERE _id = ?", new Object[]{id});
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        notifyQuotesChanged();
    }

    public void setFavorite(long id, boolean favorite) {
        ContentValues values = new ContentValues();
        values.put(ExternalDbContract.QuoteEntry.FAVORITE, favorite ? "true" : "false");
        db().update("quotes", values, "_id = ?", new String[]{String.valueOf(id)});
        notifyQuotesChanged();
    }

    public static final int BY_AUTHOR = 0;
    public static final int BY_TOPIC = 1;
    public static final int BY_QUOTE = 2;

    /** Adds up the counts per author, topic or quote and returns the top ones. */
    public List<Ranked> rank(int by, Map<Long, Long> counts, int limit) {
        Map<String, Ranked> totals = new HashMap<>();
        Cursor c = db().rawQuery("SELECT _id, Topic, " + AUTHOR_KEY_SQL
                + ", substr(QuotePlain, 1, 90) FROM quotes", null);
        try {
            while (c.moveToNext()) {
                Long n = counts.get(c.getLong(0));
                if (n == null || n <= 0) {
                    continue;
                }
                String label;
                String detail = null;
                if (by == BY_AUTHOR) {
                    label = c.getString(2);
                } else if (by == BY_TOPIC) {
                    label = c.getString(1);
                } else {
                    label = c.getString(3);
                    detail = c.getString(2);
                }
                if (label == null) {
                    continue;
                }
                String key = by == BY_QUOTE ? String.valueOf(c.getLong(0)) : label;
                Ranked r = totals.get(key);
                if (r == null) {
                    r = new Ranked();
                    r.label = label;
                    r.detail = detail;
                    totals.put(key, r);
                }
                r.count += n;
            }
        } finally {
            c.close();
        }
        List<Ranked> list = new ArrayList<>(totals.values());
        Collections.sort(list, new Comparator<Ranked>() {
            @Override
            public int compare(Ranked a, Ranked b) {
                return a.count == b.count ? a.label.compareTo(b.label) : (a.count > b.count ? -1 : 1);
            }
        });
        return list.size() > limit ? list.subList(0, limit) : list;
    }
}
