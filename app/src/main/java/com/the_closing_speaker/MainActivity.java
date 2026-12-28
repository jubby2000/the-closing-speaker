package com.the_closing_speaker;

import android.app.Activity;
import android.app.Dialog;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.app.ActivityOptionsCompat;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.core.util.Pair;
import androidx.core.view.MenuItemCompat;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import android.transition.Slide;
import android.transition.TransitionManager;
import android.util.Log;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;
import com.xwray.groupie.ExpandableGroup;
import com.xwray.groupie.Group;

public class MainActivity extends AppCompatActivity
        implements MainActivityFragment.OnFragmentInteractionListener,
        FavoritesFragment.OnFragmentInteractionListener
//        , NavigationView.OnNavigationItemSelectedListener
{

    public static final String INSET_TYPE_KEY = "inset_type";
    public static final String INSET = "inset";
    final String LOG_TAG = MainActivity.class.getSimpleName();
    private BottomNavigationView mBottomBar;
    public static String PACKAGE_NAME;
    public static Boolean mIsFavorite;
    public static int mFavoritePosition;
    static boolean calledAlready = false;
    DetailCardViewAdapter mAdapter;
    MainActivityFragment mAuthorFragment;
    MainActivityFragment mTopicFragment;
    FavoritesFragment mFavoriteFragment;
    CoordinatorLayout mCoordinatorLayout;
    ProgressBar mProgressBar;
    FragmentManager mFragmentManager = getSupportFragmentManager();
    Snackbar mSnackbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Copy the signed-in user's likes into the local database for the Favorites tab.
        LikesRepository.get().syncLikes(this, new LikesRepository.Callback<java.util.Set<Long>>() {
            @Override
            public void onResult(java.util.Set<Long> result) {
            }
        });

        PACKAGE_NAME = getApplicationContext().getPackageName();
        mAuthorFragment = new MainActivityFragment();
        mTopicFragment = new MainActivityFragment();
        mFavoriteFragment = new FavoritesFragment();

        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.LOLLIPOP) {
            getWindow().requestFeature(Window.FEATURE_CONTENT_TRANSITIONS);
//            Fade fade = new Fade();
            Slide startSlide;
            Configuration config = getResources().getConfiguration();
            if (config.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) {
                startSlide = new Slide(Gravity.START);
            } else {
                startSlide = new Slide(Gravity.LEFT);
            }

            startSlide.setInterpolator(AnimationUtils.loadInterpolator(this,
                    android.R.interpolator.linear_out_slow_in));
//
            startSlide.setDuration(300);
            startSlide.excludeTarget(android.R.id.statusBarBackground, true);
            startSlide.excludeTarget(android.R.id.navigationBarBackground, true);
//            fade.excludeTarget(android.R.id.statusBarBackground, true);
//            fade.excludeTarget(android.R.id.navigationBarBackground, true);
            getWindow().setExitTransition(startSlide);
//            getWindow().setExitTransition(fade);
        }

        setContentView(R.layout.content_main);
//        mProgressBar = (ProgressBar) findViewById(R.id.progressBarMain);
//        mProgressBar.setVisibility(View.VISIBLE);
        mBottomBar = (BottomNavigationView) findViewById(R.id.bottomBar);

        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(getString(R.string.topic_bar_title));
        }

        //Add all three fragments to the same view, but hide the ones you don't want to see until click
        mFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, mTopicFragment)
                .add(R.id.fragment_container, mAuthorFragment)
                .add(R.id.fragment_container, mFavoriteFragment)
                .hide(mAuthorFragment)
                .hide(mFavoriteFragment)
                .commit();

        mCoordinatorLayout = (CoordinatorLayout) findViewById(R.id.coordinator_layout);
        
        //To make this hide on scroll, adjust attach to attachShy with a CoordinatorLayout
//        mBottomBar = BottomBar.attachShy(mCoordinatorLayout,
//                findViewById(R.id.fragment_container), savedInstanceState);
//        mBottomBar.noTopOffset();
//        mBottomBar.noNavBarGoodness();
        mBottomBar.setOnItemSelectedListener(new NavigationBarView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem menuItem) {
                int tabId = menuItem.getItemId();
                if (tabId == R.id.tab_authors) {

//                    mProgressBar.setVisibility(View.VISIBLE);
                    if (getSupportActionBar() != null) {
                        getSupportActionBar().setTitle(getString(R.string.author_bar_title));
                    }

                    FragmentTransaction ft = mFragmentManager.beginTransaction();
                    Bundle args = new Bundle();
                    args.putString("Author", "Author");
                    mAuthorFragment = new MainActivityFragment();
                    mAuthorFragment.setArguments(args);
                    ft.setCustomAnimations(R.anim.fade_in, R.anim.fade_out);
//                    ft.setTransition(ft.TRANSIT_FRAGMENT_FADE);
                    ft.replace(R.id.fragment_container, mAuthorFragment);
//                    ft.setCustomAnimations(R.anim.fade_in, R.anim.fade_out);

                    ft.runOnCommit(new Runnable() {
                        @Override
                        public void run() {
                            updateSubtitle();
                        }
                    });
                    ft.commit();
                    // The user selected item number one.
                }
                if (tabId == R.id.tab_topics) {
                    // The user selected item number two.

//                    mProgressBar.setVisibility(View.VISIBLE);
                    if (getSupportActionBar() != null) {
                        getSupportActionBar().setTitle(getString(R.string.topic_bar_title));
                    }
                    FragmentTransaction ft = mFragmentManager.beginTransaction();
                    ft.setCustomAnimations(R.anim.fade_in, R.anim.fade_out);
//                    ft.setTransition(ft.TRANSIT_FRAGMENT_FADE);
                    ft.replace(R.id.fragment_container, mTopicFragment);
//                    ft.setCustomAnimations(R.anim.fade_in, R.anim.fade_out);

                    ft.runOnCommit(new Runnable() {
                        @Override
                        public void run() {
                            updateSubtitle();
                        }
                    });
                    ft.commit();
                }
                if (tabId == R.id.tab_favorites) {

//                    mProgressBar.setVisibility(View.VISIBLE);
                    if (getSupportActionBar() != null) {
                        getSupportActionBar().setTitle(getString(R.string.favorite_bar_title));
                    }

                    FragmentTransaction ft = mFragmentManager.beginTransaction();
                    ft.setCustomAnimations(R.anim.fade_in, R.anim.fade_out);
//                    ft.setTransition(ft.TRANSIT_FRAGMENT_FADE);
                    ft.replace(R.id.fragment_container, mFavoriteFragment);
//                    ft.setCustomAnimations(R.anim.fade_in, R.anim.fade_out);

                    ft.runOnCommit(new Runnable() {
                        @Override
                        public void run() {
                            updateSubtitle();
                        }
                    });
                    ft.commit();
                    // The user selected item number three.
                }
                return true;
            }
        });

        mBottomBar.setOnItemReselectedListener(new NavigationBarView.OnItemReselectedListener() {
            @Override
            public void onNavigationItemReselected(@NonNull MenuItem menuItem) {
                int tabId = menuItem.getItemId();
                if (tabId == R.id.tab_favorites) {
                    mFavoriteFragment.scrollToTop();
                }
                if (tabId == R.id.tab_topics) {
//                    mTopicFragment.mAdapter.getItemCount();
//                    mTopicFragment
                    mTopicFragment.scrollToTop();

                }
                if (tabId == R.id.tab_authors) {
//                    mAuthorFragment.mAdapter.collapseAllParents();
                    mAuthorFragment.scrollToTop();
                }
            }
        });
        final int navMargin = (int) (16 * getResources().getDisplayMetrics().density);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.bottomBarPill), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            android.view.ViewGroup.MarginLayoutParams params =
                    (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
            params.bottomMargin = navMargin + bars.bottom;
            v.setLayoutParams(params);
            return insets;
        });
        // The bar sits inside a floating pill, so it must not pad itself for the system bars.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(mBottomBar,
                (v, insets) -> androidx.core.view.WindowInsetsCompat.CONSUMED);
        mBottomBar.setSelectedItemId(R.id.tab_topics);



    }

    public void click(View view, Intent intent) {

        ActivityOptionsCompat options = ActivityOptionsCompat
                .makeSceneTransitionAnimation(this);

        ViewGroup root = (ViewGroup) findViewById(android.R.id.content);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            TransitionManager.beginDelayedTransition(root);
        }

        Bundle bundle = options.toBundle();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            this.startActivity(intent, bundle);
        } else {
            this.startActivity(intent);
        }

    }

//    @Override
//    public void onBackPressed() {
//        DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
//        if (drawer.isDrawerOpen(GravityCompat.START)) {
//            drawer.closeDrawer(GravityCompat.START);
//        } else {
//            super.onBackPressed();
//        }
//    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.main, menu);

        MenuItem shareMenuItem = menu.findItem(R.id.menu_share);
        shareMenuItem.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                onInviteClicked();
                return true;
            }
        });

        SearchManager searchManager =
                (SearchManager) getSystemService(Context.SEARCH_SERVICE);
        MenuItem searchMenuItem = menu.findItem(R.id.menu_search);
        SearchView searchView = (SearchView) MenuItemCompat.getActionView(searchMenuItem);
        if (searchView != null) {
            searchView.setSearchableInfo(
                    searchManager.getSearchableInfo(
                            new ComponentName(getApplicationContext(), SearchActivity.class)));
        }

        MenuItem rankings = menu.findItem(R.id.menu_rankings);
        rankings.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                startActivity(new Intent(MainActivity.this, RankingsActivity.class));
                return true;
            }
        });

        // An anonymous account has nothing to sign out of. Offer Google sign-in instead.
        boolean anonymous = AccountLink.isAnonymous();
        MenuItem signIn = menu.findItem(R.id.menu_sign_in);
        signIn.setVisible(anonymous);
        signIn.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                AccountLink.start(MainActivity.this);
                return true;
            }
        });

        MenuItem signOut = menu.findItem(R.id.menu_sign_out);
        signOut.setVisible(!anonymous);
        signOut.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                View currentView = findViewById(android.R.id.content);
                currentView.setId(R.id.menu_sign_out);
                onSignOutClick(currentView);
                return true;
            }
        });


        return true;
    }

    /** Shows how many topics or authors the visible list has, under the title. */
    public void updateSubtitle() {
        if (getSupportActionBar() == null) {
            return;
        }
        androidx.fragment.app.Fragment visible = mFragmentManager.findFragmentById(R.id.fragment_container);
        String label = visible instanceof MainActivityFragment
                ? ((MainActivityFragment) visible).getCountLabel() : null;
        getSupportActionBar().setSubtitle(label);
    }

    public void onSignOutClick(View v) {
        if (v.getId() == R.id.menu_sign_out) {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(MainActivity.this, FirebaseLoginActivity.class));
            finish();
        }
    }

    private void onInviteClicked() {
        // Firebase Invites is retired, so share the app with the normal Android share sheet.
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.invitation_title));
        intent.putExtra(Intent.EXTRA_TEXT, getString(R.string.invitation_message));
        startActivity(Intent.createChooser(intent, getString(R.string.invitation_title)));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Log.v(LOG_TAG, "onActivityResult: requestCode=" + requestCode + ", resultCode=" + resultCode + ", resultok=" + RESULT_OK);

        if (requestCode == AccountLink.REQUEST_CODE) {
            AccountLink.handleResult(this, data, new Runnable() {
                @Override
                public void run() {
                    invalidateOptionsMenu();
                    LikesRepository.get().syncLikes(MainActivity.this,
                            new LikesRepository.Callback<java.util.Set<Long>>() {
                                @Override
                                public void onResult(java.util.Set<Long> result) {
                                }
                            });
                }
            });
        }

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

    public static void setIsFavorite(Boolean isFavorite) {
        mIsFavorite = isFavorite;
    }

    public static void setFavoritePosition(int favoritePosition) {
        mFavoritePosition = favoritePosition;
    }


    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        //noinspection SimplifiableIfStatement
        if (id == R.id.action_about) {
            Intent intent = new Intent(this, AboutActivity.class);
            startActivity(intent);
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onFragmentInteraction(Uri uri) {

    }

    public void onItemClick(View v) {
        TextView textView = v.findViewById(R.id.text);
        CharSequence text = textView.getText();
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra("Topic", text);
        startActivity(intent);
    }
}
