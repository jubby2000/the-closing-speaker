package com.the_closing_speaker;

import android.content.Context;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Shows the most liked authors, topics and quotes, and what is trending this week. */
public class RankingsActivity extends AppCompatActivity {

    private static final int LIMIT = 50;

    private ListView mList;
    private TextView mEmpty;
    private LikesRepository.Stats mStats;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        EdgeToEdge.pad(root);

        TextView heading = new TextView(this);
        heading.setText(R.string.rankings_title);
        heading.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_HeadlineMedium);
        heading.setPadding(48, 48, 48, 16);
        root.addView(heading);

        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{
                        getString(R.string.rank_authors),
                        getString(R.string.rank_topics),
                        getString(R.string.rank_quotes),
                        getString(R.string.rank_trending)}));
        root.addView(spinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        mEmpty = new TextView(this);
        mEmpty.setText(R.string.rankings_empty);
        mEmpty.setPadding(48, 48, 48, 48);
        mEmpty.setVisibility(View.GONE);
        root.addView(mEmpty);

        mList = new ListView(this);
        root.addView(mList, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                show(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        LikesRepository.get().loadStats(this, new LikesRepository.Callback<LikesRepository.Stats>() {
            @Override
            public void onResult(LikesRepository.Stats stats) {
                mStats = stats;
                show(0);
            }
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void show(final int choice) {
        if (mStats == null) {
            return;
        }
        final Context app = getApplicationContext();
        final Map<Long, Long> counts = choice == 3 ? mStats.trending : mStats.likes;
        final int by = choice == 0 ? QuoteStore.BY_AUTHOR
                : choice == 1 ? QuoteStore.BY_TOPIC : QuoteStore.BY_QUOTE;
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<QuoteStore.Ranked> ranked = new QuoteStore(app).rank(by, counts, LIMIT);
                final List<String> lines = new ArrayList<>();
                int n = 1;
                for (QuoteStore.Ranked r : ranked) {
                    String line = n++ + ". " + r.label + "  (" + r.count + ")";
                    if (r.detail != null) {
                        line += "\n    " + r.detail;
                    }
                    lines.add(line);
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        mEmpty.setVisibility(lines.isEmpty() ? View.VISIBLE : View.GONE);
                        mList.setAdapter(new ArrayAdapter<>(RankingsActivity.this,
                                android.R.layout.simple_list_item_1, lines));
                    }
                });
            }
        }).start();
    }
}
