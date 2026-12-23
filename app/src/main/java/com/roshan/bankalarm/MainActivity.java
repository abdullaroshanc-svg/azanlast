package com.roshan.bankalarm;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.Date;

public class MainActivity extends Activity {
    private TextView time, next;
    private Button guard;
    private Switch on;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "ബാങ്ക് അലാറം", 26));
        time = Ui.text(this, "", 52);
        time.setOnClickListener(v -> pick());
        box.addView(time);
        Button change = Ui.button(this, "സമയം മാറ്റുക");
        change.setOnClickListener(v -> pick());
        box.addView(change);
        on = new Switch(this);
        on.setText("എല്ലാ ദിവസവും അലാറം  ");
        on.setTextSize(18);
        on.setMinHeight(Ui.dp(this, 64));
        on.setChecked(Scheduler.prefs(this).getBoolean("on", false));
        on.setOnCheckedChangeListener((v, checked) -> {
            Scheduler.prefs(this).edit().putBoolean("on", checked).apply();
            refresh();
        });
        box.addView(on);
        next = Ui.text(this, "", 16);
        box.addView(next);
        Button test = Ui.button(this, "ഇപ്പോൾ പരീക്ഷിക്കുക");
        test.setOnClickListener(v -> {
            startForegroundService(new Intent(this, AlarmService.class));
            startActivity(new Intent(this, RingActivity.class));
        });
        box.addView(test);
        guard = Ui.button(this, "");
        guard.setTextSize(14);
        guard.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        box.addView(guard);
        Button settings = Ui.button(this, "ആപ്പ് സെറ്റിംഗ്സ് (ബാറ്ററി: Unrestricted ആക്കുക)");
        settings.setTextSize(14);
        settings.setOnClickListener(v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        box.addView(settings);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(box);
        setContentView(scroll);

        requestPermissions(Build.VERSION.SDK_INT >= 33
                ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}
                : new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        if (Build.VERSION.SDK_INT >= 34
                && !getSystemService(NotificationManager.class).canUseFullScreenIntent()) {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
        String services = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        guard.setText(services != null && services.contains(getPackageName() + "/")
                ? "✓ സ്വിച്ച് ഓഫ് തടയൽ ഓണാണ്"
                : "സ്വിച്ച് ഓഫ് തടയൽ ഓഫാണ്: ഓണാക്കാൻ തൊടുക");
        if (AlarmService.ringing) startActivity(new Intent(this, RingActivity.class));
    }

    private void pick() {
        new TimePickerDialog(this, (v, hour, minute) -> {
            Scheduler.prefs(this).edit().putInt("hour", hour).putInt("minute", minute).putBoolean("on", true).apply();
            on.setChecked(true);
            refresh();
        }, Scheduler.prefs(this).getInt("hour", 5), Scheduler.prefs(this).getInt("minute", 0),
                DateFormat.is24HourFormat(this)).show();
    }

    private void refresh() {
        Scheduler.apply(this);
        Date d = new Date(Scheduler.nextTime(this));
        time.setText(DateFormat.getTimeFormat(this).format(d));
        next.setText(on.isChecked()
                ? "അടുത്ത അലാറം: " + DateFormat.getDateFormat(this).format(d) + ", " + DateFormat.getTimeFormat(this).format(d)
                : "അലാറം ഓഫാണ്");
    }
}
