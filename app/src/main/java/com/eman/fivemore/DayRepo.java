package com.eman.fivemore;

import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class DayRepo {

    public interface Callback {
        void onState(DayState s);
        void onError(String message);
    }

    /** Loads today's state. Needs internet (that is how we get the server time). */
    public static void load(Callback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onError("You are logged out.");
            return;
        }

        // A write never finishes without internet, so give up after 12 seconds
        AtomicBoolean finished = new AtomicBoolean(false);
        Handler timeout = new Handler(Looper.getMainLooper());
        Callback cb = new Callback() {
            @Override public void onState(DayState s) {
                if (finished.compareAndSet(false, true)) {
                    timeout.removeCallbacksAndMessages(null);
                    callback.onState(s);
                }
            }
            @Override public void onError(String m) {
                if (finished.compareAndSet(false, true)) {
                    timeout.removeCallbacksAndMessages(null);
                    callback.onError(m);
                }
            }
        };
        timeout.postDelayed(() -> cb.onError("Can't reach the server. Check your internet."), 12000);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference ref = db.collection("users").document(user.getUid());

        // 1) stamp the server time on our own doc  2) read it back = real server time
        ref.update("lastSeen", FieldValue.serverTimestamp())
                .continueWithTask(t -> {
                    if (!t.isSuccessful()) {
                        return Tasks.<DocumentSnapshot>forException(t.getException());
                    }
                    return ref.get(Source.SERVER);
                })
                .addOnCompleteListener(task -> {
                    DocumentSnapshot d = task.isSuccessful() ? task.getResult() : null;
                    Timestamp ts = (d != null && d.exists()) ? d.getTimestamp("lastSeen") : null;
                    if (ts == null) {
                        cb.onError("Could not load your data.");
                        return;
                    }

                    long serverMs = ts.toDate().getTime();
                    String today = DayState.dayKey(serverMs);

                    DayState s = new DayState();
                    s.uid = user.getUid();
                    s.name = d.getString("name") == null ? "" : d.getString("name");
                    s.serverOffset = serverMs - System.currentTimeMillis();
                    s.limitMinutes = DayState.num(d, "limitMinutes");
                    s.day = today;

                    if (today.equals(d.getString("day"))) {
                        s.usedSeconds = DayState.num(d, "usedSeconds");
                        s.bonusSeconds = DayState.num(d, "bonusSeconds");
                        s.giftInSeconds = DayState.num(d, "giftInSeconds");
                        s.giftedOutSeconds = DayState.num(d, "giftedOutSeconds");
                        s.questDone = Boolean.TRUE.equals(d.getBoolean("questDone"));
                        claimGifts(db, ref, s, cb);
                    } else {
                        // New day: everything starts fresh
                        Map<String, Object> reset = new HashMap<>();
                        reset.put("day", today);
                        reset.put("usedSeconds", 0);
                        reset.put("bonusSeconds", 0);
                        reset.put("giftInSeconds", 0);
                        reset.put("giftedOutSeconds", 0);
                        reset.put("questDone", false);
                        ref.update(reset).addOnCompleteListener(t -> claimGifts(db, ref, s, cb));
                    }
                });
    }

    /** Adds gifts that friends sent today to our bonus time (each gift is claimed once). */
    private static void claimGifts(FirebaseFirestore db, DocumentReference userRef,
                                   DayState s, Callback cb) {
        userRef.collection("gifts").whereEqualTo("claimed", false).get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful() || task.getResult() == null
                            || task.getResult().isEmpty()) {
                        cb.onState(s); // a gift problem must never block the app
                        return;
                    }
                    List<DocumentSnapshot> docs = new ArrayList<>(task.getResult().getDocuments());
                    int[] pending = {docs.size()};

                    for (DocumentSnapshot g : docs) {
                        if (!s.day.equals(g.getString("day"))) { // gift from another day: expired
                            if (--pending[0] == 0) cb.onState(s);
                            continue;
                        }
                        final int secs = DayState.num(g, "minutes") * 60;
                        final String from = g.getString("fromName");

                        db.runTransaction(tr -> {
                            DocumentSnapshot fresh = tr.get(g.getReference());
                            if (Boolean.TRUE.equals(fresh.getBoolean("claimed"))) return 0;
                            tr.update(userRef,
                                    "bonusSeconds", FieldValue.increment(secs),
                                    "giftInSeconds", FieldValue.increment(secs));
                            tr.update(g.getReference(), "claimed", true);
                            return secs;
                        }).addOnCompleteListener(t -> {
                            if (t.isSuccessful() && t.getResult() != null && t.getResult() > 0) {
                                s.bonusSeconds += t.getResult();
                                s.giftInSeconds += t.getResult();
                                s.newGifts.add(from + " gifted you " + (t.getResult() / 60) + " min");
                            }
                            if (--pending[0] == 0) cb.onState(s);
                        });
                    }
                });
    }

    /** Saves the seconds used so far today. */
    public static void saveUsed(DayState s) {
        FirebaseFirestore.getInstance().collection("users").document(s.uid)
                .update("usedSeconds", s.usedSeconds, "day", s.day);
    }
}