package com.eman.fivemore;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/** Decides which screen comes next. */
public class Nav {

    public static void route(Activity a) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            go(a, LoginActivity.class);
            return;
        }

        DocumentReference ref = FirebaseFirestore.getInstance()
                .collection("users").document(user.getUid());

        ref.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                Toast.makeText(a, "No connection. Check your internet.",
                        Toast.LENGTH_LONG).show();
                go(a, LoginActivity.class);
                return;
            }

            DocumentSnapshot doc = task.getResult();
            if (doc == null || !doc.exists()) {
                // Account exists but its profile doc is missing: create it, then ask for the limit
                Map<String, Object> data = new HashMap<>();
                data.put("email", user.getEmail());
                data.put("name", user.getDisplayName() == null ? "" : user.getDisplayName());
                data.put("createdAt", FieldValue.serverTimestamp());
                ref.set(data).addOnCompleteListener(t -> go(a, LimitActivity.class));
            } else if (doc.getLong("limitMinutes") == null) {
                go(a, LimitActivity.class);
            } else {
                decide(a);
            }
        });
    }

    /** Limit is set. Lock, Quest or Feed depends on today's state. */
    private static void decide(Activity a) {
        DayRepo.load(new DayRepo.Callback() {
            @Override
            public void onState(DayState s) {
                if (s.remainingSeconds() <= 0) {
                    go(a, LockActivity.class);        // limit already used up
                } else if (!s.questDone) {
                    go(a, QuestActivity.class);       // today's quest first
                } else {
                    go(a, FeedActivity.class);
                }
            }

            @Override
            public void onError(String message) {
                Toast.makeText(a, message, Toast.LENGTH_LONG).show();
                go(a, LoginActivity.class);
            }
        });
    }

    private static void go(Activity a, Class<?> target) {
        Intent i = new Intent(a, target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        a.startActivity(i);
        a.finish();
    }
}