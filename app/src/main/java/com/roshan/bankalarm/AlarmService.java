package com.roshan.bankalarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Keeps ringing until the adhan is accepted, even if the ringing screen is closed. */
public class AlarmService extends Service {
    static final String QUIET = "quiet", LOUD = "loud", STOP = "stop";
    static volatile boolean ringing = false;
    private MediaPlayer player;
    private Vibrator vibrator;
    private int oldVolume = -1;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String action = i == null ? null : i.getAction();
        if (STOP.equals(action)) {
            Scheduler.prefs(this).edit().remove("active").commit();
            stopSelf(); return START_NOT_STICKY; }
        if (!ringing) begin();
        if (QUIET.equals(action)) quiet(); else loud();
        return START_STICKY;
    }

    private void begin() {
        ringing = true;
        Scheduler.prefs(this).edit().putLong("active", System.currentTimeMillis()).commit();
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("ring", "അലാറം", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
        Intent open = new Intent(this, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 3, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        startForeground(7, new Notification.Builder(this, "ring")
                .setSmallIcon(R.drawable.ic_alarm)
                .setContentTitle("എണീക്കൂ! ബാങ്ക് കൊടുക്കാൻ സമയമായി")
                .setContentText("അലാറം നിർത്താൻ ഇവിടെ തൊടുക")
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .build());
        vibrator = getSystemService(Vibrator.class);
        oldVolume = getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM);
        Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
        // Before the first unlock the phone's own tones may be unreadable, so the app carries one.
        if (!play(uri)) play(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.beep));
    }

    private boolean play(Uri uri) {
        if (uri == null) return false;
        MediaPlayer p = new MediaPlayer();
        try {
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            p.setDataSource(this, uri);
            p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            p.setLooping(true);
            p.prepare();
            p.start();
            player = p;
            return true;
        } catch (Exception e) {
            p.release();
            return false;
        }
    }

    private void loud() {
        AudioManager am = getSystemService(AudioManager.class);
        try {
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
        } catch (SecurityException ignored) { }
        if (player != null) player.setVolume(1f, 1f);
        vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 400}, 0),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
    }

    /** Silent while listening, so the microphone hears only the person. */
    private void quiet() {
        if (player != null) player.setVolume(0f, 0f);
        vibrator.cancel();
    }

    @Override public void onDestroy() {
        ringing = false;
        if (player != null) { player.release(); player = null; }
        if (vibrator != null) vibrator.cancel();
        if (oldVolume >= 0) {
            try {
                getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, oldVolume, 0);
            } catch (SecurityException ignored) { }
        }
        super.onDestroy();
    }
}
