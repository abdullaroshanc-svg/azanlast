package com.roshan.bankalarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;

/** Saves the daily alarm time and registers it with Android. */
final class Scheduler {
    private static final long RECENT = 3 * 60 * 60 * 1000L;

    /** Device-protected, so it can be read after a restart even before the phone is unlocked. */
    static SharedPreferences prefs(Context c) {
        return c.createDeviceProtectedStorageContext().getSharedPreferences("alarm", Context.MODE_PRIVATE);
    }

    /** True if the alarm was ringing when the phone went off, or came due while it was off. */
    static boolean unfinished(Context c) {
        long now = System.currentTimeMillis();
        long active = prefs(c).getLong("active", 0), due = prefs(c).getLong("due", 0);
        return recent(active, now) || (prefs(c).getBoolean("on", false) && recent(due, now));
    }
    static boolean recent(long t, long now) { return t > 0 && t <= now && now - t < RECENT; }

    static long nextTime(Context c) {
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, prefs(c).getInt("hour", 5));
        t.set(Calendar.MINUTE, prefs(c).getInt("minute", 0));
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1);
        return t.getTimeInMillis();
    }

    static void apply(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent fire = PendingIntent.getBroadcast(c, 1, new Intent(c, AlarmReceiver.class), flags);
        am.cancel(fire);
        if (!prefs(c).getBoolean("on", false)) return;
        PendingIntent show = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), flags);
        long due = nextTime(c);
        prefs(c).edit().putLong("due", due).commit();
        am.setAlarmClock(new AlarmManager.AlarmClockInfo(due, show), fire);
    }
}
