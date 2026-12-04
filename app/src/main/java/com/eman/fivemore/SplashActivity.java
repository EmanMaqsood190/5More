package com.eman.fivemore;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public class SplashActivity extends AppCompatActivity {

    private static final int BLOCKS = 12;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        LinearLayout row = findViewById(R.id.blocksRow);
        float density = getResources().getDisplayMetrics().density;
        int size = (int) (18 * density);
        int margin = (int) (3 * density);
        int empty = ContextCompat.getColor(this, R.color.empty_block);
        int grass = ContextCompat.getColor(this, R.color.grass);

        // 12 empty blocks that fill up one by one: the app's "time blocks" idea
        for (int i = 0; i < BLOCKS; i++) {
            View block = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            block.setLayoutParams(lp);
            block.setBackgroundColor(empty);
            row.addView(block);

            handler.postDelayed(() -> block.setBackgroundColor(grass), 120L * (i + 1));
        }

        handler.postDelayed(() -> Nav.route(this), 120L * BLOCKS + 400);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}
