package com.the_closing_speaker;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.os.Build;
import android.os.Bundle;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageButton;
import android.widget.TextView;

public class QuoteDetailActivity extends AppCompatActivity {

    public static final String LOG_TAG = QuoteDetailActivity.class.getSimpleName();

    /** Opens one quote from outside a list, such as search or the home screen widget. */
    public static Intent intentFor(android.content.Context context, QuoteStore.Hit hit) {
        Intent intent = new Intent(context, QuoteDetailActivity.class);
        intent.putExtra("key", String.valueOf(hit.row.id));
        intent.putExtra("author", hit.row.author);
        intent.putExtra("quote", QuoteText.fromHtml(hit.row.quote));
        intent.putExtra("reference", hit.row.reference);
        intent.putExtra("position", 0);
        intent.putExtra("favorite", hit.favorite);
        return intent;
    }
    boolean isFavorite;
    boolean startedAsFavorite;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quote_detail);
        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

//        if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            Transition fade = new Fade();
//            fade.excludeTarget(android.R.key.statusBarBackground, true);
//            fade.excludeTarget(android.R.key.navigationBarBackground, true);
//            getWindow().setEnterTransition(fade);
//            getWindow().setExitTransition(fade);
//        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            postponeEnterTransition();
            final View decor = getWindow().getDecorView();
            decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    decor.getViewTreeObserver().removeOnPreDrawListener(this);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        startPostponedEnterTransition();
                    }
                    return true;
                }
            });
        }

        // Close with the shared-element animation running backwards.
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // If the quote was unliked here, its card leaves the Favorites list, so there is
                // nothing to shrink back into. Use the plain fade instead.
                if (startedAsFavorite && !isFavorite) {
                    finish();
                } else {
                    finishAfterTransition();
                }
            }
        });

        final Context context = this;
        EdgeToEdge.pad(findViewById(R.id.quote_detail_root));
        String author = getIntent().getStringExtra("author");
        CharSequence quote = getIntent().getCharSequenceExtra("quote");
        String reference = getIntent().getStringExtra("reference");
        final int position = getIntent().getIntExtra("position", 0);
        final String key = getIntent().getStringExtra("key");
        isFavorite = getIntent().getBooleanExtra("favorite", false);
        startedAsFavorite = isFavorite;
        Log.v(LOG_TAG, String.valueOf(key));

        final TextView authorText = (TextView) findViewById(R.id.detail_author_view);
        final TextView quoteText = (TextView) findViewById(R.id.detail_quote_view);
        final TextView referenceText = (TextView) findViewById(R.id.detail_reference_view);
        final ImageButton favoriteButton = (ImageButton) findViewById(R.id.detail_favorite_button);

        Log.v(LOG_TAG, Boolean.toString(isFavorite));
        showFavoriteIcon(favoriteButton, isFavorite);

        ImageButton copyButton = (ImageButton) findViewById(R.id.detail_copy_button);
        ImageButton shareButton = (ImageButton) findViewById(R.id.detail_share_button);

        // A card can pass names that belong to its quote, so the screen returns to that card.
        String suffix = getIntent().getStringExtra("transitionSuffix");
        if (suffix != null) {
            authorText.setTransitionName("author" + suffix);
            quoteText.setTransitionName("quote" + suffix);
            referenceText.setTransitionName("reference" + suffix);
            favoriteButton.setTransitionName("favorite" + suffix);
        }

        authorText.setText(author);
        quoteText.setText(quote);
        referenceText.setText(reference);

        //Assuming no clicks on the favorites button, we'll assume there's no change in the
        //favorites buttons and pass back 'canceled', otherwise the click listeners will
        //override this
        final Intent returnIntent = new Intent();
        setResult(Activity.RESULT_CANCELED, returnIntent);

        copyButton.setOnClickListener(view -> QuoteCopy.copy(view.getContext(),
                quoteText.getText(), authorText.getText(), referenceText.getText()));

        shareButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String copyFullQuote = QuoteCopy.format(quoteText.getText(),
                        authorText.getText(), referenceText.getText());
                Intent sharingIntent = new Intent(Intent.ACTION_SEND);
                sharingIntent.setType("text/plain");
                sharingIntent.putExtra(Intent.EXTRA_TEXT, copyFullQuote);
                startActivity(Intent.createChooser(sharingIntent, "Share this quote using"));
            }
        });

        favoriteButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {

                ContentValues values = new ContentValues();
                if (!isFavorite) {
                    values.put(ExternalDbContract.QuoteEntry.FAVORITE, "true");
                    isFavorite = true;
                    showFavoriteIcon(favoriteButton, true);
                    Intent returnIntent = new Intent();
                    returnIntent.putExtra("result", isFavorite);
                    returnIntent.putExtra("position", position);
                    returnIntent.putExtra("id", quoteId(key));
                    setResult(Activity.RESULT_OK, returnIntent);
                } else {
                    values.put(ExternalDbContract.QuoteEntry.FAVORITE, "false");
                    isFavorite = false;
                    showFavoriteIcon(favoriteButton, false);
                    Intent returnIntent = new Intent();
                    returnIntent.putExtra("result", isFavorite);
                    returnIntent.putExtra("position", position);
                    returnIntent.putExtra("id", quoteId(key));
                    setResult(Activity.RESULT_OK, returnIntent);
                }

                try {
                    LikesRepository.get().setLike(context, Long.parseLong(key), isFavorite);
                } catch (NumberFormatException e) {
                    Log.v(LOG_TAG, "No quote id to like: " + key);
                }

                UpdateDataTask updateTask =
                        new UpdateDataTask(getApplicationContext());
                updateTask.execute(ExternalDbContract.QuoteEntry.TABLE_NAME, values, "_id="
                        + key, null);


            }
        });



    }


    private static long quoteId(String key) {
        try {
            return Long.parseLong(key);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void showFavoriteIcon(ImageButton button, boolean favorite) {
        int color = favorite
                ? ContextCompat.getColor(this, R.color.favorite)
                : com.google.android.material.color.MaterialColors.getColor(button,
                        com.google.android.material.R.attr.colorOnSecondaryContainer);
        button.setImageResource(favorite ? R.drawable.ic_favorite_black_24dp
                : R.drawable.ic_favorite_border_black_24dp);
        androidx.core.widget.ImageViewCompat.setImageTintList(button,
                android.content.res.ColorStateList.valueOf(color));
    }
}
