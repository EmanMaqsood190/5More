package com.eman.fivemore;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignUpActivity extends AppCompatActivity {

    private EditText nameInput;
    private EditText emailInput;
    private EditText passwordInput;
    private EditText confirmInput;
    private TextView errorText;
    private Button signUpButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        nameInput = findViewById(R.id.nameInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmInput = findViewById(R.id.confirmInput);
        errorText = findViewById(R.id.errorText);
        signUpButton = findViewById(R.id.signUpButton);

        signUpButton.setOnClickListener(v -> signUp());
        findViewById(R.id.goLogin).setOnClickListener(v -> finish());
    }

    private void signUp() {
        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
        String password = passwordInput.getText().toString();
        String confirm = confirmInput.getText().toString();

        if (name.isEmpty()) { showError("Enter your name."); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { showError("Enter a valid email."); return; }
        if (password.length() < 6) { showError("Password must be at least 6 characters."); return; }
        if (!password.equals(confirm)) { showError("Passwords do not match."); return; }

        errorText.setVisibility(View.GONE);
        signUpButton.setEnabled(false);
        signUpButton.setText("PLEASE WAIT...");

        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(task -> {
            if (task.isSuccessful() && auth.getCurrentUser() != null) {
                String uid = auth.getCurrentUser().getUid();

                Map<String, Object> data = new HashMap<>();
                data.put("name", name);
                data.put("email", email);
                data.put("createdAt", FieldValue.serverTimestamp());

                // Create the player's profile, then Nav sends them to the limit page
                FirebaseFirestore.getInstance().collection("users").document(uid)
                        .set(data)
                        .addOnCompleteListener(t -> Nav.route(this));
            } else {
                signUpButton.setEnabled(true);
                signUpButton.setText("CREATE ACCOUNT");
                Exception e = task.getException();
                if (e instanceof FirebaseAuthUserCollisionException) {
                    showError("That email already has an account. Log in instead.");
                } else if (e instanceof FirebaseAuthWeakPasswordException) {
                    showError("Password is too weak. Use 6+ characters.");
                } else {
                    showError("Sign-up failed: " + (e == null ? "unknown error" : e.getMessage()));
                }
            }
        });
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}