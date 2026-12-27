package com.the_closing_speaker;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.Fragment;
import android.support.v4.app.LoaderManager;
import android.support.v4.content.ContextCompat;
import android.support.v4.content.CursorLoader;
import android.support.v4.content.Loader;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.robinhood.ticker.TickerUtils;
import com.robinhood.ticker.TickerView;
import com.xwray.groupie.GroupAdapter;
import com.xwray.groupie.Section;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;


/**
 * A simple {@link Fragment} subclass.
 * Activities that contain this fragment must implement the
 * {@link DetailActivityFragment.OnFragmentInteractionListener} interface
 * to handle interaction events.
 * Use the {@link DetailActivityFragment#} factory method to
 * create an instance of this fragment.
 */
public class DetailActivityFragment extends Fragment {

    final String LOG_TAG = DetailActivityFragment.class.getSimpleName();

    private OnFragmentInteractionListener mListener;
    int counter = 0;
//    private SQLiteDatabase database;
    DetailCardViewAdapter mAdapter;
    private static final int LOADER = 0;
    private int backgroundColor;
    private ArrayList<Quote> quotes;
    RecyclerView mRecyclerView;
    private List<QuoteStore.Row> mRows = new ArrayList<>();
    private Set<Long> mLikes = new HashSet<>();
    private LikesRepository.Stats mStats = new LikesRepository.Stats();
    private int mSortMode = 0; // 0 default, 1 most liked, 2 trending
    GroupAdapter groupAdapter;
    String mUserId;
    String mTopicExtra;
    TickerView mTickerView;

    public DetailActivityFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRetainInstance(true);
        setHasOptionsMenu(true);
        backgroundColor = ContextCompat.getColor(getContext(), com.the_closing_speaker.R.color.background);
        mTopicExtra = getActivity().getIntent().getStringExtra("Topic");
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment

        final View view = inflater.inflate(R.layout.fragment_detail, container, false);

//        addQuotes();

        Bundle args = new Bundle();
        args.putString("uri", ExternalDbContract.QuoteEntry.CONTENT_URI.toString());
//        getLoaderManager().initLoader(LOADER, args, this);

        mRecyclerView = (RecyclerView) view.findViewById(R.id.quote_list);

        getData();


//        recyclerView.setItemAnimator(new DefaultItemAnimator());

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
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        inflater.inflate(R.menu.menu_sort, menu);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.sort_default || id == R.id.sort_most_liked || id == R.id.sort_trending) {
            mSortMode = id == R.id.sort_most_liked ? 1 : id == R.id.sort_trending ? 2 : 0;
            item.setChecked(true);
            buildItems();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void getData() {
        groupAdapter = new GroupAdapter();
        mRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mRecyclerView.setAdapter(groupAdapter);

        final Context app = getContext().getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<QuoteStore.Row> rows = new QuoteStore(app).rowsFor(mTopicExtra);
                android.app.Activity activity = getActivity();
                if (activity == null) {
                    return;
                }
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        mRows = rows;
                        buildItems();
                        loadLikesAndStats();
                    }
                });
            }
        }).start();
    }

    /** Fetches the user's likes and the totals, then redraws with the hearts and counts. */
    private void loadLikesAndStats() {
        LikesRepository.get().syncLikes(getContext(), new LikesRepository.Callback<Set<Long>>() {
            @Override
            public void onResult(Set<Long> likes) {
                mLikes = likes;
                LikesRepository.get().loadStats(new LikesRepository.Callback<LikesRepository.Stats>() {
                    @Override
                    public void onResult(LikesRepository.Stats stats) {
                        mStats = stats;
                        if (isAdded()) {
                            buildItems();
                        }
                    }
                });
            }
        });
    }

    private void buildItems() {
        List<QuoteStore.Row> rows = new ArrayList<>(mRows);
        if (mSortMode != 0) {
            final Map<Long, Long> counts = mSortMode == 1 ? mStats.likes : mStats.trending;
            Collections.sort(rows, new Comparator<QuoteStore.Row>() {
                @Override
                public int compare(QuoteStore.Row a, QuoteStore.Row b) {
                    long x = counts.containsKey(a.id) ? counts.get(a.id) : 0;
                    long y = counts.containsKey(b.id) ? counts.get(b.id) : 0;
                    return x == y ? 0 : (x > y ? -1 : 1);
                }
            });
        }
        Section section = new Section();
        int count = 0;
        for (QuoteStore.Row row : rows) {
            count++;
            Long likes = mStats.likes.get(row.id);
            section.add(new HeartCardItem(backgroundColor, count, onClickListener,
                    onFavoriteListener, row.author, row.quote, row.reference,
                    String.valueOf(row.id), mLikes.contains(row.id),
                    String.valueOf(likes == null ? 0 : likes)));
        }
        groupAdapter.clear();
        groupAdapter.add(section);
    }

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

    @Override
    public void onResume() {
        Log.v(LOG_TAG, "onResume is called.");
        super.onResume();
//        if (counter > 0) {
//            mAdapter.notifyItemChanged(DetailActivity.getFavoritePosition());
//        }
//        counter++;
    }

    private Handler handler = new Handler();
    private HeartCardItem.OnClickListener onClickListener = new HeartCardItem.OnClickListener() {
        @Override
        public void onClick(HeartCardItem item, int position) {
            Intent intent = new Intent(DetailActivityFragment.this.getActivity(), QuoteDetailActivity.class);
            intent.putExtra("key", item.getQuoteKey());
            intent.putExtra("author", item.getAuthor());
            intent.putExtra("quote", QuoteText.fromHtml(item.getQuote()));
            intent.putExtra("reference", item.getReference());
            intent.putExtra("position", position);
            intent.putExtra("favorite", item.getIsFavorite());
            startActivity(intent);
        }
    };
    private HeartCardItem.OnFavoriteListener onFavoriteListener = new HeartCardItem.OnFavoriteListener() {
        @Override
        public void onFavorite(final HeartCardItem item, final boolean favorite) {
            item.setFavorite(favorite);
            item.notifyChanged(HeartCardItem.FAVORITE);
            long id;
            try {
                id = Long.parseLong(item.getQuoteKey());
            } catch (NumberFormatException e) {
                return;
            }
            if (favorite) {
                mLikes.add(id);
            } else {
                mLikes.remove(id);
            }
            LikesRepository.get().setLike(getContext(), id, favorite);
        }
    };

}
