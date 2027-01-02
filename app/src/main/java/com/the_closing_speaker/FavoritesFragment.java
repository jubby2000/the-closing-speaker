package com.the_closing_speaker;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import com.google.android.material.snackbar.Snackbar;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.CursorLoader;
import androidx.loader.content.Loader;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

import java.util.ArrayList;
import java.util.Random;

/**
 * Created by jacob on 4/11/16.
 */
public class FavoritesFragment extends Fragment implements LoaderManager.LoaderCallbacks<Cursor> {

    final String LOG_TAG = FavoritesFragment.class.getSimpleName();

    private OnFragmentInteractionListener mListener;
    private static final int LOADER = 0;
    int counter = 0;
    FavoritesCardViewAdapter mAdapter;
    java.util.ArrayList<Long> shownIds;
    ArrayList<Quote> quotes;
    static RecyclerView mRecyclerView;
    static LinearLayout emptyLayout;
    Button randomizeButton;
    ProgressBar mProgressBar;

    public FavoritesFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        final View view = inflater.inflate(R.layout.fragment_detail, container, false);
        mProgressBar = (ProgressBar) getActivity().findViewById(R.id.progressBarMain);

        //Use a CursorLoader to query and set data on background thread
        Bundle args = new Bundle();
        args.putString("uri", ExternalDbContract.QuoteEntry.CONTENT_URI.toString());
        mProgressBar.setVisibility(View.VISIBLE);
        getLoaderManager().initLoader(LOADER, args, this);

        //Initialize RecyclerView to set data on later
        mRecyclerView = (RecyclerView) view.findViewById(R.id.quote_list);
        emptyLayout = (LinearLayout) view.findViewById(R.id.empty_view);

        randomizeButton = (Button) emptyLayout.findViewById(R.id.random_topic_button);

        return view;

    }

    // TODO: Rename method, update argument and hook method into UI event
    public void onButtonPressed(Uri uri) {
        if (mListener != null) {
            mListener.onFragmentInteraction(uri);
        }
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (context instanceof OnFragmentInteractionListener) {
            mListener = (OnFragmentInteractionListener) context;
        } else {
            throw new RuntimeException(context.toString()
                    + " must implement OnFragmentInteractionListener");
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        mListener = null;
    }

    @Override
    public Loader<Cursor> onCreateLoader(int id, Bundle args) {

        Uri uri = Uri.parse(args.getString("uri"));

        switch (id) {
            case LOADER:
                // Returns a new CursorLoader
                return new CursorLoader(
                        getActivity(),   // Parent activity context
                        uri,        // Uri to query
                        new String[]{ExternalDbContract.QuoteEntry.QUOTE_ID,
                                "\"" + ExternalDbContract.QuoteEntry.AUTHOR_FIRST_NAME + "\"",
                                "\"" + ExternalDbContract.QuoteEntry.AUTHOR_LAST_NAME + "\"",
                                "\"" + ExternalDbContract.QuoteEntry.AUTHOR_GROUP_NAME + "\"",
                                ExternalDbContract.QuoteEntry.QUOTE,
                                ExternalDbContract.QuoteEntry.TOPIC,
                                ExternalDbContract.QuoteEntry.REFERENCE,
                                ExternalDbContract.QuoteEntry.DATE,
                                "\"" + ExternalDbContract.QuoteEntry.PAGE_NUMBER + "\"",
                                ExternalDbContract.QuoteEntry.FAVORITE},     // Projection to return (all columns)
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
    public void onLoadFinished(Loader<Cursor> loader, final Cursor quoteCursor) {


        quotes = new ArrayList<Quote>();

        if (quoteCursor != null) {
            int cursorLength = quoteCursor.getCount();
            Random random = new Random();
            int randomTopicInt = random.nextInt(cursorLength);
            quoteCursor.moveToPosition(randomTopicInt);
            final String randomTopic = quoteCursor.getString(5);
            randomizeButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent intent = new Intent(getContext(), DetailActivity.class);
                    intent.putExtra("Topic", randomTopic);
                    startActivity(intent);

                }
            });

            quoteCursor.moveToFirst();
            if (!quoteCursor.isAfterLast()) {
                do {
                    long id = quoteCursor.getLong(0);
                    String firstName = quoteCursor.getString(1);
                    String lastName = quoteCursor.getString(2);
                    String groupName = quoteCursor.getString(3);
                    String quote = quoteCursor.getString(4);
                    String topic = quoteCursor.getString(5);
                    String reference = quoteCursor.getString(6);
                    String date = quoteCursor.getString(7);
                    String pageNumber = quoteCursor.getString(8);
//                    String popularity = quoteCursor.getString(9);
                    String strFavorite = quoteCursor.getString(9);
//                    String userSubmitted = quoteCursor.getString(11);
//                    String flagged = quoteCursor.getString(12);

                    boolean favorite = false;

                    if (strFavorite.equals("false")) {
                        favorite = false;
                    } else if (strFavorite.equals("true")) {
                        favorite = true;
                    }

                    if (getActivity().getIntent().getStringExtra("Topic") == null && favorite) {
                        quotes.add(new Quote(id, firstName, lastName, groupName, topic, quote,
                                reference, date, pageNumber, favorite));
                    }


                } while (quoteCursor.moveToNext());
            }
            // The loader hands over its data again every time the screen comes back. If nothing
            // changed, keep the cards already on screen, so a returning screen transition can
            // still find the card it left from.
            java.util.ArrayList<Long> ids = new java.util.ArrayList<>();
            for (Quote q : quotes) {
                ids.add(q.id);
            }
            // Compare with the cards on screen now, which already reflect an unlike or Undo.
            if (mAdapter != null) {
                shownIds = new java.util.ArrayList<>();
                for (Quote q : mAdapter.quotes) {
                    shownIds.add(q.id);
                }
            }
            if (mAdapter != null && ids.equals(shownIds) && mRecyclerView.getAdapter() == mAdapter) {
                mProgressBar.setVisibility(View.GONE);
                return;
            }
            shownIds = ids;
            mAdapter = new FavoritesCardViewAdapter(this.getContext(), quotes);
            if (mAdapter.getItemCount() != 0 && mAdapter != null) {
                mRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
                mRecyclerView.setAdapter(mAdapter);
                setListView();
            } else {
                setEmptyView();


            }


            mProgressBar.setVisibility(View.GONE);
        }
    }

    @Override
    public void onLoaderReset(Loader<Cursor> loader) {

    }

    @Override
    public void onResume() {
        Log.v(LOG_TAG, "onResume is called.");
        super.onResume();

//        if (!(mRecyclerView.getChildCount() > 0)) {
//            mRecyclerView.setVisibility(View.GONE);
//            emptyLayout.setVisibility(View.VISIBLE);
//        } else {
//            emptyLayout.setVisibility(View.GONE);
//            mRecyclerView.setVisibility(View.VISIBLE);
//        }
        if (counter > 0) {
            if (DetailActivity.getFavoritePosition() != -1 || DetailActivity.getIsFavorite() != null) {
                Fragment favoritesFrag = new FavoritesFragment();
                getFragmentManager().beginTransaction().replace(R.id.fragment_container, favoritesFrag).commit();
            }
            if (mAdapter != null && MainActivity.getIsFavorite() != null
                    && !MainActivity.getIsFavorite() && MainActivity.mFavoriteId != -1) {
                // The quote screen already saved the unlike. Find the card by id, since the
                // list may have reloaded already, and offer Undo for it.
                mAdapter.removeByIdWithUndo(getContext(), mRecyclerView, MainActivity.mFavoriteId);
                if (mAdapter.getItemCount() == 0) {
                    setEmptyView();
                }
            }
            MainActivity.setIsFavorite(null);
            MainActivity.setFavoritePosition(-1);
            MainActivity.mFavoriteId = -1;


        }
        counter++;
    }

//    @Override
//    public void onHiddenChanged(boolean hidden) {
////        if (!hidden) {
////            Log.v(LOG_TAG, "I'm at onHidden!");
////            addQuotes();
////
////        }
//        if (!hidden) {
//
//        }
//    }

    /**
     * This interface must be implemented by activities that contain this
     * fragment to allow an interaction in this fragment to be communicated
     * to the activity and potentially other fragments contained in that
     * activity.
     * <p/>
     * See the Android Training lesson <a href=
     * "http://developer.android.com/training/basics/fragments/communicating.html"
     * >Communicating with Other Fragments</a> for more information.
     */
    public interface OnFragmentInteractionListener {
        // TODO: Update argument type and name
        void onFragmentInteraction(Uri uri);
    }

    public void scrollToTop() {
        mRecyclerView.smoothScrollToPosition(0);
    }

    public static void setEmptyView() {
        mRecyclerView.setVisibility(View.GONE);
        emptyLayout.setVisibility(View.VISIBLE);
    }

    public static void setListView() {
        mRecyclerView.setVisibility(View.VISIBLE);
        emptyLayout.setVisibility(View.GONE);
    }

    public void setNonEmptyView() {
        mRecyclerView.setVisibility(View.VISIBLE);
        emptyLayout.setVisibility(View.GONE);
    }

}
