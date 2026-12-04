package com.eman.fivemore;

import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Everything about the player's time for ONE day. */
public class DayState {
    public String uid = "";
    public String name = "";
    public String day = "";            // like 2026-12-04, taken from SERVER time
    public long serverOffset = 0;      // server time minus phone time
    public int limitMinutes = 0;
    public int usedSeconds = 0;
    public int bonusSeconds = 0;       // quest bonus + gifts received
    public int giftInSeconds = 0;      // gifts received (already counted in bonusSeconds)
    public int giftedOutSeconds = 0;   // gifts given away
    public boolean questDone = false;
    public final List<String> newGifts = new ArrayList<>();

    public int allowedSeconds() {
        return limitMinutes * 60 + bonusSeconds - giftedOutSeconds;
    }

    public int remainingSeconds() {
        return Math.max(0, allowedSeconds() - usedSeconds);
    }

    /** Current time according to the server (phone clock changes don't matter). */
    public long serverNow() {
        return System.currentTimeMillis() + serverOffset;
    }

    public long millisUntilMidnight() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(serverNow());
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis() - serverNow();
    }

    public static String dayKey(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(millis));
    }

    public static int num(DocumentSnapshot d, String field) {
        Long v = d.getLong(field);
        return v == null ? 0 : v.intValue();
    }

    /** Minutes a friend has left today, worked out from that friend's users doc. */
    public static int friendRemainingMinutes(DocumentSnapshot d, String today) {
        int limit = num(d, "limitMinutes");
        if (!today.equals(d.getString("day"))) return limit; // friend hasn't started today
        int allowed = limit * 60 + num(d, "bonusSeconds") - num(d, "giftedOutSeconds");
        return Math.max(0, allowed - num(d, "usedSeconds")) / 60;
    }
}