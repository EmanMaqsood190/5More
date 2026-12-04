package com.eman.fivemore;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One-to-one chat. New messages appear live (Firestore snapshot listener). */
public class ChatActivity extends AppCompatActivity {

    public static final String EXTRA_UID = "friendUid";
    public static final String EXTRA_NAME = "friendName";

    /** Both people get the same chat id: their two user ids, sorted and joined. */
    public static String chatId(String a, String b) {
        return a.compareTo(b) < 0 ? a + "_" + b : b + "_" + a;
    }

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<DocumentSnapshot> messages = new ArrayList<>();
    private RecyclerView recycler;
    private EditText input;
    private CollectionReference msgCol;
    private MessageAdapter adapter;
    private String myUid;
    private String myName = "";
    private boolean errorShown = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        String friendUid = getIntent().getStringExtra(EXTRA_UID);
        String friendName = getIntent().getStringExtra(EXTRA_NAME);
        if (me == null || friendUid == null) {
            finish();
            return;
        }
        myUid = me.getUid();

        ((TextView) findViewById(R.id.chatTitle)).setText(friendName == null ? "Chat" : friendName);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        input = findViewById(R.id.messageInput);
        findViewById(R.id.sendButton).setOnClickListener(v -> send());

        recycler = findViewById(R.id.messagesList);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);                 // newest message at the bottom
        recycler.setLayoutManager(lm);
        adapter = new MessageAdapter();
        recycler.setAdapter(adapter);

        db.collection("users").document(myUid).get().addOnSuccessListener(d -> {
            if (d.getString("name") != null) myName = d.getString("name");
        });

        msgCol = db.collection("chats").document(chatId(myUid, friendUid)).collection("messages");

        // Live updates. Passing "this" removes the listener when the screen closes.
        msgCol.orderBy("createdAt").addSnapshotListener(this, (snap, e) -> {
            if (e != null || snap == null) {
                if (!errorShown) {
                    errorShown = true;
                    Toast.makeText(this, "Chat error: " + (e == null ? "unknown" : e.getMessage()),
                            Toast.LENGTH_LONG).show();
                }
                return;
            }
            messages.clear();
            messages.addAll(snap.getDocuments());
            adapter.notifyDataSetChanged();
            if (!messages.isEmpty()) recycler.scrollToPosition(messages.size() - 1);
        });
    }

    private void send() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");

        Map<String, Object> m = new HashMap<>();
        m.put("from", myUid);
        m.put("fromName", myName);
        m.put("text", text);
        m.put("type", "text");
        m.put("createdAt", FieldValue.serverTimestamp());

        msgCol.add(m).addOnFailureListener(e ->
                Toast.makeText(this, "Could not send: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final LinearLayout root;
            final TextView bubble;

            Holder(View v) {
                super(v);
                root = v.findViewById(R.id.msgRoot);
                bubble = v.findViewById(R.id.msgText);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(getLayoutInflater().inflate(R.layout.item_message, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            DocumentSnapshot m = messages.get(position);
            String text = m.getString("text") == null ? "" : m.getString("text");
            boolean mine = myUid.equals(m.getString("from"));
            boolean gift = "gift".equals(m.getString("type"));

            if (gift) {                                   // special gift message, centered
                h.root.setGravity(Gravity.CENTER_HORIZONTAL);
                h.bubble.setText("* " + text + " *");
                h.bubble.setBackgroundResource(R.drawable.bg_option);
                h.bubble.setTextColor(ContextCompat.getColor(ChatActivity.this, R.color.gold));
            } else if (mine) {                            // my message, right side, green
                h.root.setGravity(Gravity.END);
                h.bubble.setText(text);
                h.bubble.setBackgroundResource(R.drawable.bg_option_selected);
                h.bubble.setTextColor(ContextCompat.getColor(ChatActivity.this, R.color.dark));
            } else {                                      // friend's message, left side
                h.root.setGravity(Gravity.START);
                h.bubble.setText(text);
                h.bubble.setBackgroundResource(R.drawable.bg_option);
                h.bubble.setTextColor(ContextCompat.getColor(ChatActivity.this, R.color.text_main));
            }
        }

        @Override
        public int getItemCount() {
            return messages.size();
        }
    }
}