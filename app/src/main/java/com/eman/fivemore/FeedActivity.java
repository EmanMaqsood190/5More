package com.eman.fivemore;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FeedActivity extends AppCompatActivity {

    private static final boolean REQUIRE_QUEST = true;
    private static final int TEST_SPEED = 1;   // 1 = real time. Use 60 to test the lock quickly
    private static final int BLOCKS = 12;
    private static final int WARN_SECONDS = 300;   // 5-minute warning
    private static final int SAVE_EVERY = 15;      // save to Firestore every 15 s

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ViewPager2 pager;
    private ReelAdapter adapter;
    private LinearLayout blocksRow;
    private final View[] blocks = new View[BLOCKS];
    private TextView timeText, warnText, statusText;
    private int emptyColor, fillColor, redColor;
    private boolean hasReels;

    private DayState state;
    private int loadId = 0;
    private int sinceSave = 0;
    private int shownFilled = -1;
    private boolean shownWarn = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feed);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        pager = findViewById(R.id.pager);
        blocksRow = findViewById(R.id.blocksRow);
        timeText = findViewById(R.id.timeText);
        warnText = findViewById(R.id.warnText);
        statusText = findViewById(R.id.statusText);
        emptyColor = ContextCompat.getColor(this, R.color.empty_block);
        fillColor = ContextCompat.getColor(this, R.color.grass);
        redColor = ContextCompat.getColor(this, R.color.red);
        buildBlocks();

        int[] reels = findReels();
        hasReels = reels.length > 0;
        if (!hasReels) {
            statusText.setText("No clips found.\nPut reel1.mp4, reel2.mp4 ... in res/raw");
            statusText.setVisibility(View.VISIBLE);
        }

        adapter = new ReelAdapter(this, reels);
        pager.setAdapter(adapter);
        pager.setOrientation(ViewPager2.ORIENTATION_VERTICAL);
        pager.setOffscreenPageLimit(1);
        if (hasReels) pager.setCurrentItem(reels.length * 500, false);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                adapter.setCurrent(position);
            }
        });

        findViewById(R.id.friendsBtn).setOnClickListener(v ->
                startActivity(new Intent(this, FriendsActivity.class)));
    }

    /** Finds reel1, reel2, ... in res/raw. */
    private int[] findReels() {
        List<Integer> ids = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            int id = getResources().getIdentifier("reel" + i, "raw", getPackageName());
            if (id != 0) ids.add(id);
        }
        int[] out = new int[ids.size()];
        for (int i = 0; i < out.length; i++) out[i] = ids.get(i);
        return out;
    }

    private void buildBlocks() {
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < BLOCKS; i++) {
            View b = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (10 * d), 1f);
            lp.setMargins((int) (2 * d), 0, (int) (2 * d), 0);
            b.setLayoutParams(lp);
            b.setBackgroundColor(emptyColor);
            blocksRow.addView(b);
            blocks[i] = b;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasReels) load();
    }

    private void load() {
        final int myLoad = ++loadId;
        stopTicking();
        shownFilled = -1;
        statusText.setText("Loading...");
        statusText.setVisibility(View.VISIBLE);

        DayRepo.load(new DayRepo.Callback() {
            @Override
            public void onState(DayState s) {
                if (myLoad != loadId || isFinishing()) return;
                state = s;

                if (REQUIRE_QUEST && !s.questDone) {
                    Nav.route(FeedActivity.this); // quest first
                    return;
                }
                if (s.remainingSeconds() <= 0) {
                    goLock();
                    return;
                }
                for (String msg : s.newGifts) {
                    Toast.makeText(FeedActivity.this, msg, Toast.LENGTH_LONG).show();
                }
                statusText.setVisibility(View.GONE);
                render();
                adapter.setCurrent(pager.getCurrentItem());
                adapter.setActive(true);
                handler.postDelayed(tick, 1000);
            }

            @Override
            public void onError(String message) {
                if (myLoad != loadId || isFinishing()) return;
                statusText.setText(message + "\n\nTap to retry");
                statusText.setOnClickListener(v -> load());
            }
        });
    }

    /** Runs once per second while the feed is on screen. */
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (state == null) return;
            state.usedSeconds += TEST_SPEED;
            sinceSave++;
            render();

            if (state.remainingSeconds() <= 0) {
                DayRepo.saveUsed(state);
                goLock();
                return;
            }
            if (sinceSave >= SAVE_EVERY) {
                sinceSave = 0;
                DayRepo.saveUsed(state);
                // Midnight passed while the app was open: start a fresh day
                if (!DayState.dayKey(state.serverNow()).equals(state.day)) {
                    load();
                    return;
                }
            }
            handler.postDelayed(this, 1000);
        }
    };

    private void render() {
        int allowed = Math.max(1, state.allowedSeconds());
        int used = Math.min(state.usedSeconds, allowed);
        int filled = (int) (BLOCKS * (long) used / allowed);   // blocks fill as time is used
        int rem = state.remainingSeconds();
        boolean warn = rem <= WARN_SECONDS;

        if (filled != shownFilled || warn != shownWarn) {
            int color = warn ? redColor : fillColor;           // red during the 5-minute warning
            for (int i = 0; i < BLOCKS; i++) {
                blocks[i].setBackgroundColor(i < filled ? color : emptyColor);
            }
            shownFilled = filled;
            shownWarn = warn;
        }

        String t = String.format(Locale.US, "%d:%02d left", rem / 60, rem % 60);
        if (state.giftInSeconds > 0) t += "   +" + (state.giftInSeconds / 60) + " min gifts";
        timeText.setText(t);
        warnText.setVisibility(warn ? View.VISIBLE : View.GONE);
    }

    private void goLock() {
        adapter.setActive(false);
        startActivity(new Intent(this, LockActivity.class));
        finish();
    }

    private void stopTicking() {
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        loadId++;               // ignore any load still in flight
        stopTicking();
        adapter.setActive(false);
        if (state != null) DayRepo.saveUsed(state);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        adapter.releaseAll();
    }
}