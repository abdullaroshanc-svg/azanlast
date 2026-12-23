package com.roshan.bankalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores the alarm after a restart, and rings again at once if it was never properly stopped. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction());
        boolean boot = a.equals(Intent.ACTION_BOOT_COMPLETED) || a.equals(Intent.ACTION_LOCKED_BOOT_COMPLETED);
        if (boot && !AlarmService.ringing && Scheduler.unfinished(c))
            c.startForegroundService(new Intent(c, AlarmService.class));
        Scheduler.apply(c);
    }
}
