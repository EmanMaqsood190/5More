package com.eman.fivemore;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FriendsActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private LinearLayout requestsBox, friendsBox;
    private TextView requestsTitle, emptyText;
    private DayState state;
    private String myUid;
    private int refreshId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friends);

        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null) {
            Nav.route(this);
            return;
        }
        myUid = me.getUid();

        requestsBox = findViewById(R.id.requestsBox);
        friendsBox = findViewById(R.id.friendsBox);
        requestsTitle = findViewById(R.id.requestsTitle);
        emptyText = findViewById(R.id.emptyText);

        findViewById(R.id.addFriendButton).setOnClickListener(v ->
                startActivity(new Intent(this, AddFriendActivity.class)));
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.logoutButton).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Nav.route(this);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (myUid != null) refresh();
    }

    private void refresh() {
        final int id = ++refreshId;
        DayRepo.load(new DayRepo.Callback() {
            @Override
            public void onState(DayState s) {
                if (id != refreshId) return;
                state = s;
                loadRequests(id);
                loadFriends(id);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(FriendsActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Requests other people sent to me. */
    private void loadRequests(int id) {
        db.collection("requests").whereEqualTo("to", myUid).get().addOnCompleteListener(task -> {
            if (id != refreshId) return;
            requestsBox.removeAllViews();
            QuerySnapshot q = task.isSuccessful() ? task.getResult() : null;
            boolean any = q != null && !q.isEmpty();
            requestsTitle.setVisibility(any ? View.VISIBLE : View.GONE);
            if (!any) return;

            for (DocumentSnapshot r : q.getDocuments()) {
                View row = getLayoutInflater().inflate(R.layout.item_request, requestsBox, false);
                ((TextView) row.findViewById(R.id.reqName))
                        .setText(r.getString("fromName") + "\n" + r.getString("fromEmail"));
                row.findViewById(R.id.acceptButton).setOnClickListener(v -> accept(r));
                row.findViewById(R.id.declineButton).setOnClickListener(v ->
                        r.getReference().delete().addOnCompleteListener(t -> refresh()));
                requestsBox.addView(row);
            }
        });
    }

    private void accept(DocumentSnapshot r) {
        String other = r.getString("from");
        if (other == null) return;

        boolean meFirst = myUid.compareTo(other) < 0;
        String a = meFirst ? myUid : other;
        String b = meFirst ? other : myUid;

        Map<String, Object> names = new HashMap<>();
        names.put(myUid, state.name);
        names.put(other, r.getString("fromName") == null ? "Friend" : r.getString("fromName"));

        Map<String, Object> friendship = new HashMap<>();
        friendship.put("members", Arrays.asList(a, b));
        friendship.put("names", names);
        friendship.put("createdAt", FieldValue.serverTimestamp());

        db.collection("friendships").document(a + "_" + b).set(friendship)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        r.getReference().delete().addOnCompleteListener(t -> refresh());
                    } else {
                        Exception e = task.getException();
                        Toast.makeText(this, "Could not accept: "
                                        + (e == null ? "unknown error" : e.getMessage()),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    /** My close friends, each with today's remaining minutes. Tap a row to chat. */
    @SuppressWarnings("unchecked")
    private void loadFriends(int id) {
        db.collection("friendships").whereArrayContains("members", myUid).get()
                .addOnCompleteListener(task -> {
                    if (id != refreshId) return;
                    friendsBox.removeAllViews();
                    QuerySnapshot q = task.isSuccessful() ? task.getResult() : null;
                    if (q == null || q.isEmpty()) {
                        emptyText.setVisibility(View.VISIBLE);
                        return;
                    }
                    emptyText.setVisibility(View.GONE);

                    for (DocumentSnapshot f : q.getDocuments()) {
                        List<String> members = (List<String>) f.get("members");
                        if (members == null || members.size() != 2) continue;
                        String other = members.get(0).equals(myUid) ? members.get(1) : members.get(0);

                        Map<String, Object> names = (Map<String, Object>) f.get("names");
                        String name = (names != null && names.get(other) != null)
                                ? String.valueOf(names.get(other)) : "Friend";

                        db.collection("users").document(other).get().addOnSuccessListener(u -> {
                            if (id != refreshId) return;
                            int mins = DayState.friendRemainingMinutes(u, state.day);
                            View row = getLayoutInflater()
                                    .inflate(R.layout.item_friend, friendsBox, false);
                            ((TextView) row.findViewById(R.id.friendName)).setText(name);
                            ((TextView) row.findViewById(R.id.friendInfo))
                                    .setText(mins + " min left today  |  tap to chat");
                            row.setOnClickListener(v -> openChat(other, name));
                            row.findViewById(R.id.giftButton)
                                    .setOnClickListener(v -> onGiftClick(other, name));
                            friendsBox.addView(row);
                        });
                    }
                });
    }

    private void openChat(String friendUid, String friendName) {
        Intent i = new Intent(this, ChatActivity.class);
        i.putExtra(ChatActivity.EXTRA_UID, friendUid);
        i.putExtra(ChatActivity.EXTRA_NAME, friendName);
        startActivity(i);
    }

    /** Shows the gift amounts the giver can afford (5, 10, 15, 20, 25, 30 min). */
    private void onGiftClick(String friendUid, String friendName) {
        int canGive = state.remainingSeconds() / 60;

        List<Integer> options = new ArrayList<>();
        for (int m = 5; m <= 30; m += 5) {
            if (m <= canGive) options.add(m);      // only what you can afford
        }
        if (options.isEmpty()) {
            Toast.makeText(this, "You need at least 5 min left to gift.", Toast.LENGTH_LONG).show();
            return;
        }

        String[] labels = new String[options.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = options.get(i) + " min";

        new AlertDialog.Builder(this)
                .setTitle("Gift to " + friendName + " (you have " + canGive + " min)")
                .setItems(labels, (d, which) -> sendGift(friendUid, friendName, options.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Takes the minutes from me, creates the gift and the chat message in ONE transaction. */
    private void sendGift(String friendUid, String friendName, int minutes) {
        final int seconds = minutes * 60;
        DocumentReference myRef = db.collection("users").document(myUid);
        DocumentReference giftRef = db.collection("users").document(friendUid)
                .collection("gifts").document();
        DocumentReference msgRef = db.collection("chats")
                .document(ChatActivity.chatId(myUid, friendUid))
                .collection("messages").document();

        db.runTransaction(tr -> {
            DocumentSnapshot me = tr.get(myRef);

            if (!state.day.equals(me.getString("day"))) {
                throw new FirebaseFirestoreException("A new day started. Try again.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }
            int remaining = DayState.num(me, "limitMinutes") * 60
                    + DayState.num(me, "bonusSeconds")
                    - DayState.num(me, "giftedOutSeconds")
                    - DayState.num(me, "usedSeconds");
            if (seconds > remaining) {
                throw new FirebaseFirestoreException("You don't have enough time left.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }

            // 1) subtract from me
            tr.update(myRef, "giftedOutSeconds", FieldValue.increment(seconds));

            // 2) the gift for my friend (they claim it next time their app loads)
            Map<String, Object> gift = new HashMap<>();
            gift.put("from", myUid);
            gift.put("fromName", state.name);
            gift.put("minutes", minutes);
            gift.put("day", state.day);
            gift.put("claimed", false);
            gift.put("createdAt", FieldValue.serverTimestamp());
            tr.set(giftRef, gift);

            // 3) a special gift message in our chat
            Map<String, Object> msg = new HashMap<>();
            msg.put("from", myUid);
            msg.put("fromName", state.name);
            msg.put("type", "gift");
            msg.put("text", state.name + " gifted " + friendName + " " + minutes + " min");
            msg.put("createdAt", FieldValue.serverTimestamp());
            tr.set(msgRef, msg);
            return null;
        }).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Toast.makeText(this, "Gifted " + minutes + " min to " + friendName,
                        Toast.LENGTH_LONG).show();
            } else {
                Exception e = task.getException();
                Toast.makeText(this, "Gift failed: "
                                + (e == null ? "unknown error" : e.getMessage()),
                        Toast.LENGTH_LONG).show();
            }
            refresh();
        });
    }
}