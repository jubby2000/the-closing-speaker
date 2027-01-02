package com.the_closing_speaker;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.Timestamp;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Likes live in Firestore at users/{uid}/likes/{quoteId}. Totals come from the single
 * document stats/current, which Cloud Functions rebuild. See docs/firestore-design.md.
 */
public class LikesRepository {

    public interface Callback<T> {
        void onResult(T result);
    }

    public static class Stats {
        public final Map<Long, Long> likes = new HashMap<>();
        public final Map<Long, Long> trending = new HashMap<>();
    }

    private static LikesRepository instance;

    public static synchronized LikesRepository get() {
        if (instance == null) {
            instance = new LikesRepository();
        }
        return instance;
    }

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private String uid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? null : user.getUid();
    }

    /**
     * Loads the signed-in user's likes, copies them into the local database, then calls back
     * on the main thread. On any failure the callback gets an empty set.
     */
    public void syncLikes(final Context context, final Callback<Set<Long>> callback) {
        final Context app = context.getApplicationContext();
        String uid = uid();
        if (uid == null) {
            callback.onResult(new HashSet<Long>());
            return;
        }
        db.collection("users").document(uid).collection("likes").get()
                .addOnCompleteListener(new OnCompleteListener<QuerySnapshot>() {
                    @Override
                    public void onComplete(Task<QuerySnapshot> task) {
                        final Set<Long> ids = new HashSet<>();
                        if (task.isSuccessful() && task.getResult() != null) {
                            for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                                Long id = parseId(doc.getId());
                                if (id != null) {
                                    ids.add(id);
                                }
                            }
                            new Thread(new Runnable() {
                                @Override
                                public void run() {
                                    new QuoteStore(app).applyLikes(ids);
                                }
                            }).start();
                        }
                        callback.onResult(ids);
                    }
                });
    }

    /**
     * Loads stats/current and adds this phone's own likes and unlikes that the snapshot does not
     * include yet. The snapshot is only rebuilt every few hours, so without this a new like would
     * not show in the count, and removing it could show -1. On any failure the callback gets
     * empty maps plus those pending changes.
     */
    public void loadStats(final Context context, final Callback<Stats> callback) {
        final Context app = context.getApplicationContext();
        db.document("stats/current").get().addOnCompleteListener(new OnCompleteListener<DocumentSnapshot>() {
            @Override
            public void onComplete(Task<DocumentSnapshot> task) {
                Stats stats = new Stats();
                long builtAt = 0;
                if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                    DocumentSnapshot doc = task.getResult();
                    readCounts(doc.get("likes"), stats.likes);
                    readCounts(doc.get("trending"), stats.trending);
                    Timestamp updated = doc.getTimestamp("updatedAt");
                    if (updated != null) {
                        builtAt = updated.toDate().getTime();
                    }
                }
                applyPending(app, builtAt, stats);
                callback.onResult(stats);
            }
        });
    }

    // Pending changes: quote id -> "delta:timeMillis", where delta is +1 (liked) or -1 (unliked).
    private static final String PENDING = "pending_likes";
    // Allow for the delay between a like and the server counting it, and for clock drift.
    private static final long MARGIN_MS = 5 * 60 * 1000;

    private static SharedPreferences pending(Context context) {
        return context.getSharedPreferences(PENDING, Context.MODE_PRIVATE);
    }

    private static void recordPending(Context context, long quoteId, boolean liked) {
        SharedPreferences prefs = pending(context);
        String key = String.valueOf(quoteId);
        String old = prefs.getString(key, null);
        int delta = liked ? 1 : -1;
        if (old != null && Integer.parseInt(old.split(":")[0]) == -delta) {
            // A like then an unlike (or the reverse) before the snapshot caught up cancel out.
            prefs.edit().remove(key).apply();
        } else {
            prefs.edit().putString(key, delta + ":" + System.currentTimeMillis()).apply();
        }
    }

    private static void applyPending(Context context, long builtAt, Stats stats) {
        SharedPreferences prefs = pending(context);
        SharedPreferences.Editor edit = prefs.edit();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            Long id = parseId(e.getKey());
            String[] parts = String.valueOf(e.getValue()).split(":");
            if (id == null || parts.length != 2) {
                edit.remove(e.getKey());
                continue;
            }
            int delta = Integer.parseInt(parts[0]);
            long at = Long.parseLong(parts[1]);
            if (builtAt > at + MARGIN_MS) {
                // The snapshot already counts this change.
                edit.remove(e.getKey());
                continue;
            }
            adjust(stats.likes, id, delta);
            adjust(stats.trending, id, delta);
        }
        edit.apply();
    }

    private static void adjust(Map<Long, Long> counts, long id, int delta) {
        long n = Math.max(0, (counts.containsKey(id) ? counts.get(id) : 0) + delta);
        if (n == 0) {
            counts.remove(id);
        } else {
            counts.put(id, n);
        }
    }

    @SuppressWarnings("unchecked")
    private static void readCounts(Object field, Map<Long, Long> out) {
        if (!(field instanceof Map)) {
            return;
        }
        for (Map.Entry<String, Object> e : ((Map<String, Object>) field).entrySet()) {
            Long id = parseId(e.getKey());
            if (id != null && e.getValue() instanceof Number) {
                out.put(id, ((Number) e.getValue()).longValue());
            }
        }
    }

    /** Likes or unlikes a quote, in Firestore and in the local database. */
    public void setLike(final Context context, final long quoteId, final boolean liked) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                new QuoteStore(app).setFavorite(quoteId, liked);
            }
        }).start();

        String uid = uid();
        if (uid == null) {
            return;
        }
        recordPending(app, quoteId, liked);
        if (liked) {
            Map<String, Object> data = new HashMap<>();
            data.put("createdAt", FieldValue.serverTimestamp());
            db.collection("users").document(uid).collection("likes")
                    .document(String.valueOf(quoteId)).set(data);
        } else {
            db.collection("users").document(uid).collection("likes")
                    .document(String.valueOf(quoteId)).delete();
        }
    }

    /**
     * Deletes every like this user saved, in Firestore. Used before deleting the account, so no
     * favorites are left behind. Calls back with true when they are all gone.
     */
    public void deleteAllLikes(final Callback<Boolean> callback) {
        String uid = uid();
        if (uid == null) {
            callback.onResult(true);
            return;
        }
        final com.google.firebase.firestore.CollectionReference likes =
                db.collection("users").document(uid).collection("likes");
        likes.get().addOnCompleteListener(new OnCompleteListener<QuerySnapshot>() {
            @Override
            public void onComplete(Task<QuerySnapshot> task) {
                if (!task.isSuccessful() || task.getResult() == null) {
                    callback.onResult(false);
                    return;
                }
                java.util.List<DocumentSnapshot> docs = task.getResult().getDocuments();
                if (docs.isEmpty()) {
                    callback.onResult(true);
                    return;
                }
                // A batch holds at most 500 writes.
                final java.util.List<Task<Void>> commits = new java.util.ArrayList<>();
                for (int i = 0; i < docs.size(); i += 400) {
                    com.google.firebase.firestore.WriteBatch batch = db.batch();
                    for (DocumentSnapshot doc : docs.subList(i, Math.min(i + 400, docs.size()))) {
                        batch.delete(doc.getReference());
                    }
                    commits.add(batch.commit());
                }
                com.google.android.gms.tasks.Tasks.whenAllSuccess(commits)
                        .addOnCompleteListener(new OnCompleteListener<java.util.List<Object>>() {
                            @Override
                            public void onComplete(Task<java.util.List<Object>> all) {
                                callback.onResult(all.isSuccessful());
                            }
                        });
            }
        });
    }

    private static Long parseId(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
