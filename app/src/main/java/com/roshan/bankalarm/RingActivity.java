package com.roshan.bankalarm;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.UserManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;

/** Ringing screen: stops only after the adhan is recited (or a 60 second emergency hold). */
public class RingActivity extends Activity implements RecognitionListener {
    // Tune these after trying with your own voice.
    static final float LOUD_DB = 5f;          // how loud counts as reciting near the phone (about -2 to 10)
    static final long VOICE_NEEDED = 90_000;  // this much loud recitation is enough if words are not recognised
    static final long SILENCE_LIMIT = 15_000; // quiet for this long: the alarm comes back

    private final Handler h = new Handler(Looper.getMainLooper());
    private AdhanMatcher matcher = new AdhanMatcher();
    private SpeechRecognizer rec;
    private boolean listening, finished;
    private long voiceMs, lastRms, lastVoice;
    private TextView status, parts;
    private Button start;
    private CountDownTimer hold;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        box.addView(Ui.text(this, "എണീക്കൂ!", 40));
        status = Ui.text(this, "അലാറം നിർത്താൻ എണീറ്റുനിന്ന് ബാങ്ക് കൊടുക്കുക", 18);
        box.addView(status);
        parts = Ui.text(this, "", 18);
        box.addView(parts);
        start = Ui.button(this, "ബാങ്ക് കൊടുക്കാം");
        start.setOnClickListener(v -> begin());
        box.addView(start);
        Button sos = Ui.button(this, "അത്യാവശ്യം: 60 സെക്കൻഡ് അമർത്തിപ്പിടിക്കുക");
        sos.setTextSize(13);
        sos.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                hold = new CountDownTimer(60_000, 1000) {
                    @Override public void onTick(long ms) { sos.setText((ms / 1000 + 1) + " സെക്കൻഡ് കൂടി"); }
                    @Override public void onFinish() { success(); }
                }.start();
            } else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                if (hold != null) hold.cancel();
                sos.setText("അത്യാവശ്യം: 60 സെക്കൻഡ് അമർത്തിപ്പിടിക്കുക");
            }
            return true;
        });
        box.addView(sos);
        setContentView(box);
        show();
    }

    private void service(String action) {
        startService(new Intent(this, AlarmService.class).setAction(action));
    }

    private void begin() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
            return;
        }
        if (!getSystemService(UserManager.class).isUserUnlocked()) {
            status.setText("ഫോൺ ഇപ്പോൾ ഓണായതേയുള്ളൂ. ആദ്യം അൺലോക്ക് ചെയ്യുക, എന്നിട്ട് ബാങ്ക് കൊടുക്കുക");
            getSystemService(KeyguardManager.class).requestDismissKeyguard(this, null);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText("ഈ ഫോണിൽ ശബ്ദം തിരിച്ചറിയാനുള്ള സൗകര്യമില്ല. Google ആപ്പ് ഇൻസ്റ്റാൾ ചെയ്യുക. ഇപ്പോൾ അത്യാവശ്യ ബട്ടൺ ഉപയോഗിക്കുക.");
            return;
        }
        matcher = new AdhanMatcher();
        voiceMs = 0;
        lastRms = lastVoice = SystemClock.elapsedRealtime();
        listening = true;
        start.setEnabled(false);
        status.setText("കേൾക്കുന്നുണ്ട്. ഫോണിനടുത്തുനിന്ന് ഉച്ചത്തിൽ വിളിക്കുക");
        service(AlarmService.QUIET);
        show();
        listen();
        h.postDelayed(watch, 1000);
    }

    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (!listening) return;
            if (SystemClock.elapsedRealtime() - lastVoice > SILENCE_LIMIT) {
                giveUp("ബാങ്ക് നിന്നുപോയി. വീണ്ടും തുടങ്ങുക");
            } else h.postDelayed(this, 1000);
        }
    };

    private final Runnable again = this::listen;

    private void listen() {
        if (!listening) return;
        if (rec != null) rec.destroy();
        rec = SpeechRecognizer.createSpeechRecognizer(this);
        rec.setRecognitionListener(this);
        lastRms = SystemClock.elapsedRealtime();
        rec.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5));
    }

    private void relisten(long delay) {
        h.removeCallbacks(again);
        if (listening) h.postDelayed(again, delay);
    }

    private void stopListening() {
        listening = false;
        h.removeCallbacksAndMessages(null);
        if (rec != null) { rec.destroy(); rec = null; }
        start.setEnabled(true);
    }

    private void giveUp(String message) {
        stopListening();
        status.setText(message);
        if (AlarmService.ringing) service(AlarmService.LOUD);
    }

    private void success() {
        if (finished) return;
        finished = true;
        stopListening();
        service(AlarmService.STOP);
        finishAndRemoveTask();
    }

    private void take(Bundle b) {
        if (!listening || b == null) return;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (r == null) return;
        for (String s : r) if (matcher.feed(s)) lastVoice = SystemClock.elapsedRealtime();
        show();
        if (matcher.done()) success();
    }

    private void show() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < AdhanMatcher.LABELS.length; i++)
            s.append(matcher.heard[i] ? "✓ " : "○ ").append(AdhanMatcher.LABELS[i]).append('\n');
        if (listening) s.append("ശബ്ദം: ").append(voiceMs / 1000).append(" / ").append(VOICE_NEEDED / 1000).append(" സെക്കൻഡ്");
        parts.setText(s);
    }

    @Override public void onRmsChanged(float db) {
        if (!listening) return;
        long now = SystemClock.elapsedRealtime();
        if (db >= LOUD_DB) {
            voiceMs += Math.min(now - lastRms, 500);
            lastVoice = now;
            show();
            if (voiceMs >= VOICE_NEEDED) { success(); return; }
        }
        lastRms = now;
    }
    @Override public void onPartialResults(Bundle b) { take(b); }
    @Override public void onResults(Bundle b) { take(b); relisten(100); }
    @Override public void onError(int code) {
        if (code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            giveUp("മൈക്കിനുള്ള അനുമതി നൽകുക");
            return;
        }
        if (code == SpeechRecognizer.ERROR_NETWORK || code == SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
            status.setText("ഇന്റർനെറ്റ് ഇല്ല. ഉച്ചത്തിൽ ബാങ്ക് തുടരുക");
        relisten(400);
    }
    @Override public void onReadyForSpeech(Bundle b) { }
    @Override public void onBeginningOfSpeech() { }
    @Override public void onBufferReceived(byte[] b) { }
    @Override public void onEndOfSpeech() { }
    @Override public void onEvent(int t, Bundle b) { }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) begin();
    }

    /** Leaving the screen brings the sound back. */
    @Override protected void onStop() {
        super.onStop();
        if (!finished && listening) giveUp("വീണ്ടും തുടങ്ങുക");
    }
    @Override protected void onDestroy() {
        if (hold != null) hold.cancel();
        stopListening();
        super.onDestroy();
    }
    @Override public void onBackPressed() { /* blocked on purpose */ }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_UP) return true;
        return super.dispatchKeyEvent(e);
    }
}
