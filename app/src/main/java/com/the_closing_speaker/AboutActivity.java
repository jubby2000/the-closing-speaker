package com.the_closing_speaker;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.NonNull;
import com.google.android.material.snackbar.Snackbar;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.Loader;
import androidx.loader.content.CursorLoader;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AboutActivity extends AppCompatActivity implements LoaderManager.LoaderCallbacks<Cursor> {

    private static final int QUOTES_LOADER = 0;
    private TextView mTotalAuthors;
    private TextView mTotalTopics;
    private TextView mTotalQuotes;
    private Button mDeleteButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        mTotalQuotes = statTile(R.id.stat_quotes, R.string.stat_quotes);
        mTotalAuthors = statTile(R.id.stat_authors, R.string.stat_authors);
        mTotalTopics = statTile(R.id.stat_topics, R.string.stat_topics);
        mDeleteButton = (Button) findViewById(R.id.delete_account_button);

        findViewById(R.id.share_app_button).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.invitation_title));
            intent.putExtra(Intent.EXTRA_TEXT, getString(R.string.invitation_message));
            startActivity(Intent.createChooser(intent, getString(R.string.invitation_title)));
        });

        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        Bundle quoteArgs = new Bundle();
        quoteArgs.putString("uri", ExternalDbContract.QuoteEntry.CONTENT_URI.toString());
        getSupportLoaderManager().initLoader(QUOTES_LOADER, quoteArgs, this);

    }

    /** Sets a stat tile's label and returns its number view. */
    private TextView statTile(int tileId, int labelRes) {
        View tile = findViewById(tileId);
        ((TextView) tile.findViewById(R.id.stat_label)).setText(labelRes);
        return tile.findViewById(R.id.stat_number);
    }

    private static String count(int n) {
        return NumberFormat.getNumberInstance(Locale.US).format(n);
    }

    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {

        Uri uri = Uri.parse(args.getString("uri"));

        ExternalDbOpenHelper dbOpenHelper = new ExternalDbOpenHelper(this);
        dbOpenHelper.openDataBase();

        //TODO fix this. I think returning all columns is slowing things down.
        switch (id) {
            case QUOTES_LOADER:
                return new CursorLoader(
                        this,   // Parent activity context
                        uri,        // Uri to query
                        null,     // Projection to return (all columns)
                        null,            // No selection clause
                        null,            // No selection arguments
                        null             // Default sort order
                );

            default:
                // An invalid id was passed in
                return null;
        }
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor cursor) {

        switch (loader.getId()) {
            case QUOTES_LOADER:
                if (cursor != null) {
                    mTotalQuotes.setText(count(cursor.getCount()));

                    List<String> authors = new ArrayList<>();
                    for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
                        if (cursor.getString(3) == null) {
                            String fullName = cursor.getString(1) + " " + cursor.getString(2);
                            if (!authors.contains(fullName)) {
                                authors.add(fullName);
                            }
                        } else {
                            if (!authors.contains(cursor.getString(3))) {
                                authors.add(cursor.getString(3));
                            }
                        }
                    }

                    mTotalAuthors.setText(count(authors.size()));

                    List<String> topics = new ArrayList<>();
                    for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext()) {
                        if (cursor.getString(5) != null) {
                            String topic = cursor.getString(5);
                            if (!topics.contains(topic)) {
                                topics.add(topic);
                            }
                        }
                    }
                    mTotalTopics.setText(count(topics.size()));

                }
                break;
        }

        mDeleteButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(final View v) {
                CharSequence deleteIt = "Nuke it";
                CharSequence dontDeleteIt = "Cancel";
                CharSequence deleteMessage = "You're about to delete your account and all associated activity - this CANNOT be recovered. Proceed?";
                CharSequence deleteMessageTitle = "Account Deletion";


                DialogInterface.OnClickListener deleteItListener = new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        v.setId(R.id.delete_account_button);
                        onDeleteClick(v);
                    }
                };


                AlertDialog.Builder alertDialogBuilder = new AlertDialog.Builder(v.getContext());
                alertDialogBuilder.setPositiveButton(deleteIt, deleteItListener);
                alertDialogBuilder.setCancelable(true);
                alertDialogBuilder.setMessage(deleteMessage);
                alertDialogBuilder.setTitle(deleteMessageTitle);
                alertDialogBuilder.setNegativeButton(dontDeleteIt, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                    }
                });

                AlertDialog dialog = alertDialogBuilder.create();
                dialog.show();
            }
        });
    }

    @Override
    public void onLoaderReset(Loader<Cursor> loader) {

    }

    public void onDeleteClick(final View v) {
        if(v.getId() == R.id.delete_account_button) {
            // Remove the saved favorites first, so none are left behind, then the account.
            LikesRepository.get().deleteAllLikes(new LikesRepository.Callback<Boolean>() {
                @Override
                public void onResult(Boolean likesGone) {
                    if (!likesGone) {
                        Snackbar.make(v, "Unable to delete your account - please try again", Snackbar.LENGTH_LONG).show();
                        return;
                    }
                    deleteUser(v);
                }
            });
        }
    }

    private void deleteUser(final View v) {
        {
            FirebaseAuth.getInstance()
                    .getCurrentUser().delete()
                    .addOnCompleteListener(new OnCompleteListener<Void>() {
                        @Override
                        public void onComplete(@NonNull Task<Void> task) {
                            if (task.isSuccessful()) {
                                // Deletion succeeded
                                startActivity(new Intent(AboutActivity.this, FirebaseLoginActivity.class));
                                finish();
                            } else {
                                Snackbar.make(v, "Unable to delete your account - please try again", Snackbar.LENGTH_LONG).show();
                                // Deletion failed
                            }
                        }
                    });
        }
    }
}
