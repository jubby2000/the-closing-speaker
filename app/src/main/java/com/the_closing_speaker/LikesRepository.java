package com.the_closing_speaker;

import android.content.Context;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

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

    /** Loads stats/current. On any failure the callback gets empty maps. */
    public void loadStats(final Callback<Stats> callback) {
        db.document("stats/current").get().addOnCompleteListener(new OnCompleteListener<DocumentSnapshot>() {
            @Override
            public void onComplete(Task<DocumentSnapshot> task) {
                Stats stats = new Stats();
                if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                    DocumentSnapshot doc = task.getResult();
                    readCounts(doc.get("likes"), stats.likes);
                    readCounts(doc.get("trending"), stats.trending);
                }
                callback.onResult(stats);
            }
        });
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

    private static Long parseId(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
