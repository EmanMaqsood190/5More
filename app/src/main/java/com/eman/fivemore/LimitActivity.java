package com.eman.fivemore;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

/** One-time daily limit setup. Once saved, the Firestore rules refuse any change. */
public class LimitActivity extends AppCompatActivity {

    private static final int[] MINUTES = {30, 45, 60, 90, 120};

    private TextView[] options;
    private TextView errorText;
    private Button lockButton;
    private int selected = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_limit);

        options = new TextView[]{
                findViewById(R.id.opt30), findViewById(R.id.opt45), findViewById(R.id.opt60),
                findViewById(R.id.opt90), findViewById(R.id.opt120)};
        errorText = findViewById(R.id.errorText);
        lockButton = findViewById(R.id.lockButton);

        for (int i = 0; i < options.length; i++) {
            final int index = i;
            options[i].setOnClickListener(v -> select(index));
        }
        lockButton.setOnClickListener(v -> confirm());
    }

    private void select(int index) {
        selected = index;
        errorText.setVisibility(View.GONE);
        for (int i = 0; i < options.length; i++) {
            boolean on = (i == index);
            options[i].setBackgroundResource(on ? R.drawable.bg_option_selected : R.drawable.bg_option);
            options[i].setTextColor(ContextCompat.getColor(this, on ? R.color.dark : R.color.text_main));
        }
    }

    private void confirm() {
        if (selected < 0) {
            showError("Pick a limit first.");
            return;
        }
        int minutes = MINUTES[selected];
        new AlertDialog.Builder(this)
                .setTitle("Lock in " + minutes + " min?")
                .setMessage("This can NEVER be changed. Are you sure?")
                .setNegativeButton("Go back", null)
                .setPositiveButton("Lock it in", (d, w) -> save(minutes))
                .show();
    }

    private void save(int minutes) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Nav.route(this);
            return;
        }

        lockButton.setEnabled(false);
        lockButton.setText("SAVING...");

        Map<String, Object> data = new HashMap<>();
        data.put("limitMinutes", minutes);
        data.put("limitSetAt", FieldValue.serverTimestamp());

        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
                .set(data, SetOptions.merge())
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Nav.route(this);
                    } else {
                        lockButton.setEnabled(true);
                        lockButton.setText("LOCK IT IN");
                        Exception e = task.getException();
                        showError("Could not save: " + (e == null ? "unknown error" : e.getMessage()));
                    }
                });
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}