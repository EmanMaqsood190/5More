package com.eman.fivemore;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class AddFriendActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private EditText emailInput;
    private TextView statusText, resultName;
    private LinearLayout resultBox;
    private Button sendButton;

    private String myUid, myName = "", myEmail = "";
    private final Set<String> friendIds = new HashSet<>();
    private final Set<String> sentIds = new HashSet<>();
    private String foundUid = "", foundName = "";

    @Override
    @SuppressWarnings("unchecked")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_friend);

        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null) {
            finish();
            return;
        }
        myUid = me.getUid();
        myEmail = me.getEmail() == null ? "" : me.getEmail();

        emailInput = findViewById(R.id.emailInput);
        statusText = findViewById(R.id.statusText);
        resultBox = findViewById(R.id.resultBox);
        resultName = findViewById(R.id.resultName);
        sendButton = findViewById(R.id.sendButton);

        findViewById(R.id.searchButton).setOnClickListener(v -> search());
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        sendButton.setOnClickListener(v -> sendRequest());

        // Preload: my name, my friends, requests I already sent
        db.collection("users").document(myUid).get().addOnSuccessListener(d -> {
            if (d.getString("name") != null) myName = d.getString("name");
        });
        db.collection("friendships").whereArrayContains("members", myUid).get()
                .addOnSuccessListener(q -> {
                    for (DocumentSnapshot f : q.getDocuments()) {
                        List<String> members = (List<String>) f.get("members");
                        if (members != null) friendIds.addAll(members);
                    }
                });
        db.collection("requests").whereEqualTo("from", myUid).get()
                .addOnSuccessListener(q -> {
                    for (DocumentSnapshot r : q.getDocuments()) {
                        if (r.getString("to") != null) sentIds.add(r.getString("to"));
                    }
                });
    }

    private void say(String text) {
        statusText.setText(text);
    }

    private void search() {
        String typed = emailInput.getText().toString().trim();
        resultBox.setVisibility(View.GONE);
        if (typed.isEmpty()) {
            say("Type an email first.");
            return;
        }
        Set<String> variants = new LinkedHashSet<>();
        variants.add(typed);
        variants.add(typed.toLowerCase(Locale.ROOT));
        say("Searching...");

        db.collection("users").whereIn("email", new ArrayList<>(variants)).limit(1).get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception e = task.getException();
                        say("Search failed: " + (e == null ? "unknown error" : e.getMessage()));
                        return;
                    }
                    QuerySnapshot q = task.getResult();
                    if (q == null || q.isEmpty()) {
                        say("No player with that email.");
                        return;
                    }
                    DocumentSnapshot d = q.getDocuments().get(0);
                    foundUid = d.getId();
                    foundName = d.getString("name") == null ? "Player" : d.getString("name");

                    if (foundUid.equals(myUid)) {
                        say("That's you.");
                        return;
                    }
                    if (friendIds.contains(foundUid)) {
                        say(foundName + " is already your friend.");
                        return;
                    }
                    say("");
                    resultName.setText(foundName + "\n" + d.getString("email"));
                    boolean sent = sentIds.contains(foundUid);
                    sendButton.setEnabled(!sent);
                    sendButton.setText(sent ? "REQUEST SENT" : "SEND REQUEST");
                    resultBox.setVisibility(View.VISIBLE);
                });
    }

    private void sendRequest() {
        sendButton.setEnabled(false);
        Map<String, Object> m = new HashMap<>();
        m.put("from", myUid);
        m.put("fromName", myName);
        m.put("fromEmail", myEmail);
        m.put("to", foundUid);
        m.put("toName", foundName);
        m.put("createdAt", FieldValue.serverTimestamp());

        db.collection("requests").document(myUid + "_" + foundUid).set(m)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        sentIds.add(foundUid);
                        sendButton.setText("REQUEST SENT");
                        say("Request sent to " + foundName + ".");
                    } else {
                        sendButton.setEnabled(true);
                        Exception e = task.getException();
                        say("Could not send: " + (e == null ? "unknown error" : e.getMessage()));
                    }
                });
    }
}