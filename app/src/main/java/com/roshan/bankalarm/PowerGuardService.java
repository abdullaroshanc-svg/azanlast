package com.roshan.bankalarm;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

/** While the alarm is ringing, closes the power menu as soon as it opens. Does nothing at other times. */
public class PowerGuardService extends AccessibilityService {
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!AlarmService.ringing || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        String pkg = String.valueOf(e.getPackageName());
        // Some phones have a power button in the quick settings panel too.
        if (Build.VERSION.SDK_INT >= 31 && pkg.contains("systemui"))
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
        if (PowerMenu.matches(pkg, String.valueOf(e.getClassName()), String.valueOf(e.getText()))) {
            close();
            h.postDelayed(this::close, 250); // again, in case the menu was still animating in
        }
    }
    private void close() { if (AlarmService.ringing) performGlobalAction(GLOBAL_ACTION_BACK); }
    @Override public void onInterrupt() { }
}
