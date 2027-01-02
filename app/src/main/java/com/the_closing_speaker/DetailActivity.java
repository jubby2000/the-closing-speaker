package com.the_closing_speaker;

import android.view.MenuItem;
import android.view.View;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import android.transition.Fade;
import android.util.Log;
import android.widget.TextView;


public class DetailActivity extends AppCompatActivity implements DetailActivityFragment.OnFragmentInteractionListener{


    public static Boolean mIsFavorite;
    public static int mFavoritePosition = -1;
    // Remove the below line after defining your own ad unit ID.
    //TODO take care of this
    private static final String TOAST_TEXT = "Test ads are being shown. "
            + "To show live ads, replace the ad unit ID in res/values/strings.xml with your own ad unit ID.";

    private int mSortMode = 0;

    public static final String LOG_TAG = DetailActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.LOLLIPOP) {
//            Slide slide = new Slide(Gravity.END);
//            slide.setInterpolator(AnimationUtils.loadInterpolator(this,
//                    android.R.interpolator.fast_out_slow_in));
//            slide.setDuration(300);
//            slide.excludeTarget(android.R.id.statusBarBackground, true);
//            slide.excludeTarget(android.R.id.navigationBarBackground, true);
//            getWindow().setEnterTransition(slide);
            Fade fade = new Fade();
            fade.excludeTarget(android.R.id.statusBarBackground, true);
            fade.excludeTarget(android.R.id.navigationBarBackground, true);
            getWindow().setEnterTransition(fade);
//
        }

        setContentView(R.layout.activity_detail);

        // Toasts the test ad message on the screen. Remove this after defining your own ad unit ID.
//        Toast.makeText(this, TOAST_TEXT, Toast.LENGTH_LONG).show();

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.detail_fragment_container, new DetailActivityFragment(), "detail")
                .commitAllowingStateLoss();

        String topicName = getIntent().getStringExtra("Topic");
        Toolbar toolbar = (Toolbar) findViewById(R.id.detail_toolbar);
        setSupportActionBar(toolbar);

        if (topicName != null && getSupportActionBar() != null) {
            com.google.android.material.appbar.CollapsingToolbarLayout collapsing =
                    (com.google.android.material.appbar.CollapsingToolbarLayout) findViewById(R.id.detail_collapsing_toolbar);
            collapsing.setTitle(topicName);
            getSupportActionBar().setTitle(null);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        final com.google.android.material.button.MaterialButton sortButton =
                (com.google.android.material.button.MaterialButton) findViewById(R.id.sort_button);
        final int[] shortLabels = {R.string.sort_default_short, R.string.sort_most_liked_short,
                R.string.sort_trending_short};
        final int[] longLabels = {R.string.sort_default, R.string.sort_most_liked, R.string.sort_trending};
        // When the bar collapses, the sort button sits in the toolbar row. Keep the small title
        // clear of it, so a long name ends in "…" before the button.
        final androidx.appcompat.widget.Toolbar bar = (androidx.appcompat.widget.Toolbar) findViewById(R.id.detail_toolbar);
        sortButton.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int gap = Math.round(8 * getResources().getDisplayMetrics().density);
            int end = (bar.getWidth() - v.getLeft()) + gap;
            if (end > 0 && bar.getTitleMarginEnd() != end) {
                bar.setTitleMarginEnd(end);
            }
        });
        sortButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(
                        DetailActivity.this, view);
                for (int i = 0; i < longLabels.length; i++) {
                    menu.getMenu().add(0, i, i, longLabels[i]).setCheckable(true).setChecked(i == mSortMode);
                }
                menu.getMenu().setGroupCheckable(0, true, true);
                menu.setOnMenuItemClickListener(new androidx.appcompat.widget.PopupMenu.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(MenuItem item) {
                        mSortMode = item.getItemId();
                        sortButton.setText(shortLabels[mSortMode]);
                        androidx.fragment.app.Fragment fragment =
                                getSupportFragmentManager().findFragmentByTag("detail");
                        if (fragment instanceof DetailActivityFragment) {
                            ((DetailActivityFragment) fragment).setSortMode(mSortMode);
                        }
                        return true;
                    }
                });
                menu.show();
            }
        });

    }
    @Override
    public void onFragmentInteraction(Uri uri) {

    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1) {
            Log.v(LOG_TAG, "I made it to the request code.");
            if(resultCode == Activity.RESULT_OK){
                int position = data.getIntExtra("position", 0);
                mFavoritePosition = position;
                Log.v(LOG_TAG, String.valueOf(position));
                boolean isFavorite = data.getBooleanExtra("result", false);
                mIsFavorite = isFavorite;
                Log.v(LOG_TAG, "Position is: " + position + ". And favorite status is: " + isFavorite);
            } else if (resultCode == Activity.RESULT_CANCELED) {
                mIsFavorite = null;
                mFavoritePosition = -1;
            }
        }
    }

    public static Boolean getIsFavorite() {
        return mIsFavorite;
    }

    public static int getFavoritePosition() {
        return mFavoritePosition;
    }

//    @Override
//    public void onRestart() {
//        super.onRestart();
//
//        int p = getFavoritePosition();
//        Boolean b = getIsFavorite();
//        if (p != -1 || b != null) {
//            getSupportFragmentManager().beginTransaction()
//                    .replace(R.id.detail_fragment_container, new DetailActivityFragment(), "detail")
//                    .commitAllowingStateLoss();
//        }
//    }
}
