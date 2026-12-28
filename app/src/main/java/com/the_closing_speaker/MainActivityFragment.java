package com.the_closing_speaker;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.ContactsContract;
import androidx.annotation.ColorRes;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.core.content.ContextCompat;
import androidx.loader.content.CursorLoader;
import androidx.loader.content.Loader;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;

import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.xwray.groupie.ExpandableGroup;
import com.xwray.groupie.Group;
import com.xwray.groupie.GroupAdapter;
import com.the_closing_speaker.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public class MainActivityFragment extends Fragment {

    private final String LOG_TAG = MainActivityFragment.class.getSimpleName();

//    AToZAdapter mAdapter;
    GroupAdapter mAdapter;

    private OnFragmentInteractionListener mListener;
    private ArrayList<Topic> topics;
    private int backgroundColor;

    Bundle extras;
    RecyclerView mRecyclerView;
    private AlphabetRail mRail;
    private TextView mBubble;
    private final java.util.Map<String, ExpandableGroup> mGroupsByLetter = new java.util.LinkedHashMap<>();
    private String mCountLabel;
    ProgressBar mProgressBar;

    public MainActivityFragment() {
        // Required empty public constructor
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        backgroundColor = ContextCompat.getColor(getContext(), com.the_closing_speaker.R.color.background);
        mAdapter = new GroupAdapter();

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        final View view = inflater.inflate(com.the_closing_speaker.R.layout.fragment_main, container, false);
        extras = getArguments();

        mRecyclerView = (RecyclerView) view.findViewById(com.the_closing_speaker.R.id.topic_list);
        mRail = (AlphabetRail) view.findViewById(com.the_closing_speaker.R.id.alphabet_rail);
        mBubble = (TextView) view.findViewById(com.the_closing_speaker.R.id.rail_bubble);
        mRail.setListener(new AlphabetRail.Listener() {
            @Override
            public void onLetter(String letter) {
                ExpandableGroup group = mGroupsByLetter.get(letter);
                if (group != null) {
                    int position = mAdapter.getAdapterPosition(group);
                    ((LinearLayoutManager) mRecyclerView.getLayoutManager())
                            .scrollToPositionWithOffset(position, 0);
                }
                mBubble.setText(letter);
                mBubble.setVisibility(View.VISIBLE);
            }

            @Override
            public void onRelease() {
                mBubble.setVisibility(View.GONE);
            }
        });
        mProgressBar = (ProgressBar) getActivity().findViewById(com.the_closing_speaker.R.id.progressBarMain);
        mProgressBar.setVisibility(View.VISIBLE);
//        SimpleDividerItemDecoration dividerItemDecoration =
//                new SimpleDividerItemDecoration(getContext());


        Bundle args = new Bundle();
        args.putString("uri", ExternalDbContract.QuoteEntry.CONTENT_URI.toString());
//        getLoaderManager().initLoader(LOADER, args, this);

        getData();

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

    }

    @Override
    public void onStart() {
        super.onStart();
        try {
            mListener = (OnFragmentInteractionListener) getActivity();
        } catch (ClassCastException e) {
            throw new ClassCastException(getActivity().toString()
                    + " must implement OnFragmentInteractionListener");
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        mListener = null;
    }

    private void getData() {
        final Context app = getContext().getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                QuoteStore store = new QuoteStore(app);
                final TreeSet<String> topicSet = store.topics();
                final TreeSet<String> authorSet = store.authorKeys();
                android.app.Activity activity = getActivity();
                if (activity == null) {
                    return;
                }
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isAdded()) {
                            setData(topicSet, authorSet);
                        }
                    }
                });
            }
        }).start();
    }

    private void setData(TreeSet<String> topicSet, TreeSet<String> authorSet) {
        // The topics tab has no arguments, the authors tab does.
        boolean authors = extras != null;
        TreeSet<String> names = authors ? authorSet : topicSet;

        java.util.LinkedHashMap<String, List<String>> byLetter = new java.util.LinkedHashMap<>();
        for (String name : names) {
            String letter = name.substring(0, 1).toUpperCase();
            List<String> list = byLetter.get(letter);
            if (list == null) {
                list = new ArrayList<>();
                byLetter.put(letter, list);
            }
            list.add(name);
        }

        int colorIndex = 0;
        for (java.util.Map.Entry<String, List<String>> entry : byLetter.entrySet()) {
            List<String> list = entry.getValue();
            String subtitle = list.get(0);
            if (list.size() > 1) {
                subtitle += " and " + (list.size() - 1) + " more";
            }
            ExpandableGroup group = new ExpandableGroup(
                    new ExpandableHeaderItem(entry.getKey(), subtitle, colorIndex));
            group.add(new ChipsItem(list, colorIndex));
            mAdapter.add(group);
            mGroupsByLetter.put(entry.getKey(), group);
            colorIndex++;
        }
        mRail.setLetters(new ArrayList<>(byLetter.keySet()));
        mCountLabel = names.size() + (authors ? " authors" : " topics");
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).updateSubtitle();
        }

        mRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mRecyclerView.setAdapter(mAdapter);

        mProgressBar.setVisibility(View.GONE);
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



    public String getCountLabel() {
        return mCountLabel;
    }

    public void scrollToTop() {
        mRecyclerView.smoothScrollToPosition(0);
    }

}
