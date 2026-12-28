package com.the_closing_speaker;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.search.SearchView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The full-screen search that opens from the search bar on the main screen. It shows recent
 * searches while the box is empty, and matching topics, authors and quotes as you type.
 */
public class SearchScreen {

    private static final int MAX_QUOTES = 50;
    private static final int MAX_RECENT = 5;
    private static final String PREFS = "search";
    private static final String KEY_RECENT = "recent";

    private final ComponentActivity activity;
    private final SearchView searchView;
    private final QuoteStore store;
    private final Adapter adapter = new Adapter();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private String currentQuery = "";

    public SearchScreen(ComponentActivity activity, SearchView searchView, RecyclerView results) {
        this.activity = activity;
        this.searchView = searchView;
        this.store = new QuoteStore(activity);

        results.setLayoutManager(new LinearLayoutManager(activity));
        results.setAdapter(adapter);

        searchView.getEditText().addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                runSearch(s.toString());
            }
        });
        searchView.getEditText().setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                saveRecent(currentQuery);
                searchView.clearFocusAndHideKeyboard();
                return true;
            }
            return false;
        });

        final OnBackPressedCallback back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                searchView.hide();
            }
        };
        activity.getOnBackPressedDispatcher().addCallback(activity, back);
        searchView.addTransitionListener((view, previous, next) -> {
            back.setEnabled(next == SearchView.TransitionState.SHOWING
                    || next == SearchView.TransitionState.SHOWN);
            if (next == SearchView.TransitionState.SHOWING) {
                runSearch(searchView.getText().toString());
            }
        });

        runSearch("");
    }

    private void runSearch(final String query) {
        currentQuery = query.trim();
        final String q = currentQuery;
        if (q.isEmpty()) {
            adapter.show(recentRows());
            return;
        }
        worker.execute(() -> {
            final QuoteStore.SearchResult result = store.search(q, MAX_QUOTES);
            main.post(() -> {
                if (q.equals(currentQuery)) {
                    adapter.show(resultRows(q, result));
                }
            });
        });
    }

    private List<Row> recentRows() {
        List<Row> rows = new ArrayList<>();
        List<String> recent = recent();
        if (recent.isEmpty()) {
            return rows;
        }
        rows.add(Row.header(activity.getString(R.string.search_recent)));
        for (String r : recent) {
            rows.add(Row.recent(r));
        }
        return rows;
    }

    private List<Row> resultRows(String q, QuoteStore.SearchResult result) {
        List<Row> rows = new ArrayList<>();
        if (result.topics.isEmpty() && result.authors.isEmpty() && result.quotes.isEmpty()) {
            rows.add(Row.message(activity.getString(R.string.search_no_results, q)));
            return rows;
        }
        if (!result.topics.isEmpty()) {
            rows.add(Row.header(activity.getString(R.string.search_topics)));
            rows.add(Row.chips(result.topics));
        }
        if (!result.authors.isEmpty()) {
            rows.add(Row.header(activity.getString(R.string.search_authors)));
            rows.add(Row.chips(result.authors));
        }
        if (!result.quotes.isEmpty()) {
            rows.add(Row.header(activity.getString(R.string.search_quotes, result.quoteCount)));
            for (QuoteStore.Hit hit : result.quotes) {
                rows.add(Row.quote(hit, q));
            }
        }
        return rows;
    }

    // Recent searches, newest first.

    private List<String> recent() {
        String raw = prefs().getString(KEY_RECENT, "");
        List<String> out = new ArrayList<>();
        for (String s : raw.split("\n")) {
            if (!s.trim().isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    private void saveRecent(String query) {
        String q = query.trim();
        if (q.isEmpty()) {
            return;
        }
        List<String> list = recent();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).equalsIgnoreCase(q)) {
                list.remove(i);
            }
        }
        list.add(0, q);
        while (list.size() > MAX_RECENT) {
            list.remove(list.size() - 1);
        }
        prefs().edit().putString(KEY_RECENT, android.text.TextUtils.join("\n", list)).apply();
    }

    private SharedPreferences prefs() {
        return activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // Opening results.

    private void openTopicOrAuthor(String name) {
        saveRecent(currentQuery);
        Intent intent = new Intent(activity, DetailActivity.class);
        intent.putExtra("Topic", name);
        activity.startActivity(intent);
    }

    private void openQuote(QuoteStore.Hit hit) {
        saveRecent(currentQuery);
        Intent intent = new Intent(activity, QuoteDetailActivity.class);
        intent.putExtra("key", String.valueOf(hit.row.id));
        intent.putExtra("author", hit.row.author);
        intent.putExtra("quote", QuoteText.fromHtml(hit.row.quote));
        intent.putExtra("reference", hit.row.reference);
        intent.putExtra("position", 0);
        intent.putExtra("favorite", hit.favorite);
        activity.startActivity(intent);
    }

    /** A short part of the quote around the first match, with the match in bold color. */
    static CharSequence snippet(String plain, String query, int highlight) {
        if (plain == null) {
            return "";
        }
        plain = plain.replaceAll("\\s+", " ").trim();
        String lower = plain.toLowerCase(Locale.ROOT);
        int at = lower.indexOf(query.toLowerCase(Locale.ROOT));
        String prefix = "";
        int start = 0;
        if (at > 60) {
            start = plain.lastIndexOf(' ', at - 40);
            start = start < 0 ? at - 40 : start + 1;
            prefix = "…";
        }
        String text = prefix + plain.substring(start);
        SpannableString out = new SpannableString(text);
        if (at >= 0) {
            int s = at - start + prefix.length();
            int e = s + query.length();
            out.setSpan(new ForegroundColorSpan(highlight), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return out;
    }

    // The list.

    private static final class Row {
        static final int HEADER = 0;
        static final int CHIPS = 1;
        static final int QUOTE = 2;
        static final int RECENT = 3;
        static final int MESSAGE = 4;

        final int type;
        String text;
        List<String> names;
        QuoteStore.Hit hit;
        String query;

        Row(int type) {
            this.type = type;
        }

        static Row header(String text) {
            Row r = new Row(HEADER);
            r.text = text;
            return r;
        }

        static Row chips(List<String> names) {
            Row r = new Row(CHIPS);
            r.names = names;
            return r;
        }

        static Row quote(QuoteStore.Hit hit, String query) {
            Row r = new Row(QUOTE);
            r.hit = hit;
            r.query = query;
            return r;
        }

        static Row recent(String text) {
            Row r = new Row(RECENT);
            r.text = text;
            return r;
        }

        static Row message(String text) {
            Row r = new Row(MESSAGE);
            r.text = text;
            return r;
        }
    }

    private final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private List<Row> rows = new ArrayList<>();

        void show(List<Row> rows) {
            this.rows = rows;
            notifyDataSetChanged();
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position).type;
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            int layout;
            switch (viewType) {
                case Row.CHIPS:
                    layout = R.layout.item_search_chips;
                    break;
                case Row.QUOTE:
                    layout = R.layout.item_search_quote;
                    break;
                case Row.RECENT:
                    layout = R.layout.item_search_recent;
                    break;
                case Row.MESSAGE:
                    layout = R.layout.item_search_message;
                    break;
                default:
                    layout = R.layout.item_search_header;
            }
            return new RecyclerView.ViewHolder(inflater.inflate(layout, parent, false)) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            final Row row = rows.get(position);
            View v = holder.itemView;
            switch (row.type) {
                case Row.CHIPS: {
                    ChipGroup group = (ChipGroup) v;
                    group.removeAllViews();
                    for (final String name : row.names) {
                        Chip chip = new Chip(v.getContext());
                        chip.setText(name);
                        chip.setOnClickListener(c -> openTopicOrAuthor(name));
                        group.addView(chip);
                    }
                    break;
                }
                case Row.QUOTE: {
                    int highlight = MaterialColors.getColor(v, androidx.appcompat.R.attr.colorPrimary);
                    ((TextView) v.findViewById(R.id.search_quote_text))
                            .setText(snippet(row.hit.plain, row.query, highlight));
                    ((TextView) v.findViewById(R.id.search_quote_author)).setText(row.hit.row.author);
                    v.setOnClickListener(c -> openQuote(row.hit));
                    break;
                }
                case Row.RECENT:
                    ((TextView) v.findViewById(R.id.search_recent_text)).setText(row.text);
                    v.setOnClickListener(c -> {
                        searchView.setText(row.text);
                        searchView.getEditText().setSelection(row.text.length());
                    });
                    break;
                default:
                    ((TextView) v).setText(row.text);
            }
        }
    }
}
