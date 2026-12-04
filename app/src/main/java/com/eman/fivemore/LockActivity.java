package com.eman.fivemore;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

import java.util.Locale;

/** Shown when the daily limit is used up. Stays locked until midnight (server time). */
public class LockActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView countdownText;
    private DayState state;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lock);
        countdownText = findViewById(R.id.countdownText);

        findViewById(R.id.logoutButton).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Nav.route(this);
        });

        // Back button just leaves the app, it can't go back to the reels
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        countdownText.setText("...");
        DayRepo.load(new DayRepo.Callback() {
            @Override
            public void onState(DayState s) {
                if (isFinishing()) return;
                for (String msg : s.newGifts) {
                    Toast.makeText(LockActivity.this, msg, Toast.LENGTH_LONG).show();
                }
                if (s.remainingSeconds() > 0) {   // new day, or a friend gifted time
                    Nav.route(LockActivity.this);
                    return;
                }
                state = s;
                handler.post(countdown);
            }

            @Override
            public void onError(String message) {
                countdownText.setText(message);
            }
        });
    }

    private final Runnable countdown = new Runnable() {
        @Override
        public void run() {
            if (state == null) return;
            long ms = state.millisUntilMidnight();
            if (ms <= 0) {
                Nav.route(LockActivity.this);
                return;
            }
            long sec = ms / 1000;
            countdownText.setText(String.format(Locale.US, "%02d:%02d:%02d",
                    sec / 3600, (sec % 3600) / 60, sec % 60));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
    }
}