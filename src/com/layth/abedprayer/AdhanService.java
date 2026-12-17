package com.layth.abedprayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/**
 * Foreground service that plays the adhan alert fully, even with screen off.
 * Priority: user's custom audio file (per-prayer override, else global)
 * -> bundled Arabic voice announcement "حان الآن وقت أذان ..." (assets/adhan_*.mp3,
 * works even if the phone has no Arabic TTS) -> Arabic TTS -> default tone.
 */
public class AdhanService extends Service {
    public static final String ACTION_STOP = "com.layth.abedprayer.STOP_ADHAN";
    private static final String CHANNEL = "adhan";
    private MediaPlayer player;
    private TextToSpeech tts;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean finished;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            finish();
            return START_NOT_STICKY;
        }
        int prayer = intent != null ? intent.getIntExtra("prayer", PrayCalc.MAGHRIB) : PrayCalc.MAGHRIB;
        boolean pre = intent != null && intent.getBooleanExtra("pre", false);
        boolean preview = intent != null && intent.getBooleanExtra("preview", false);
        String name = PrayCalc.NAMES_AR[prayer];
        String announcement = "حان الآن وقت أذان " + name;

        createChannel();
        if (pre) {
            int mins = Prefs.preAlert(this);
            Notification n = buildNotification("اقترب وقت " + name,
                    "بعد " + mins + " دقائق يحين وقت أذان " + name, true);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(500 + prayer, n);
            // Foreground requirement: show briefly then stop.
            startForeground(400 + prayer, n);
            handler.postDelayed(() -> finish(), 3000);
            return START_NOT_STICKY;
        }

        startForeground(400 + prayer, buildNotification(announcement,
                "اضغط إيقاف لإسكات الأذان", false));

        String uriStr = Prefs.audioUri(this, prayer);
        if (uriStr != null) {
            if (playUri(Uri.parse(uriStr))) return START_NOT_STICKY;
        }
        if (playBundled(prayer)) {
            handler.postDelayed(() -> finish(), 10 * 60 * 1000L);
            return START_NOT_STICKY;
        }
        speakOrTone(announcement);
        // Safety stop after 10 minutes no matter what.
        handler.postDelayed(() -> finish(), 10 * 60 * 1000L);
        return START_NOT_STICKY;
    }

    private boolean playUri(Uri uri) {
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setDataSource(this, uri);
            player.setOnCompletionListener(mp -> finish());
            player.setOnErrorListener((mp, what, extra) -> { finish(); return true; });
            player.prepare();
            player.start();
            return true;
        } catch (Exception e) {
            if (player != null) { try { player.release(); } catch (Exception ignored) {} player = null; }
            return false;
        }
    }

    private static final String[] BUNDLED = {
            "adhan_fajr.mp3", "adhan_sunrise.mp3", "adhan_dhuhr.mp3",
            "adhan_asr.mp3", "adhan_maghrib.mp3", "adhan_isha.mp3"};

    /** Plays the bundled announcement twice; returns false if unavailable. */
    private boolean playBundled(int prayer) {
        try {
            AssetFileDescriptor afd = getAssets().openFd(BUNDLED[prayer]);
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            final int[] playsLeft = {1}; // one repeat after the first play
            player.setOnCompletionListener(mp -> {
                if (playsLeft[0]-- > 0) {
                    handler.postDelayed(() -> {
                        try { mp.seekTo(0); mp.start(); } catch (Exception e) { finish(); }
                    }, 700);
                } else {
                    handler.postDelayed(() -> finish(), 1000);
                }
            });
            player.setOnErrorListener((mp, what, extra) -> { finish(); return true; });
            player.prepare();
            player.start();
            return true;
        } catch (Exception e) {
            if (player != null) { try { player.release(); } catch (Exception ignored) {} player = null; }
            return false;
        }
    }

    private void speakOrTone(final String announcement) {
        try {
            tts = new TextToSpeech(this, status -> {
                boolean ok = false;
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    int r = tts.setLanguage(new Locale("ar"));
                    ok = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
                }
                if (ok) {
                    tts.setSpeechRate(0.9f);
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String id) {}
                        @Override public void onDone(String id) { handler.postDelayed(() -> finish(), 1500); }
                        @Override public void onError(String id) { handler.post(() -> playTone()); }
                    });
                    // Announce twice for clarity.
                    tts.speak(announcement, TextToSpeech.QUEUE_FLUSH, null, "adhan1");
                    tts.speak(announcement, TextToSpeech.QUEUE_ADD, null, "adhan2");
                } else {
                    playTone();
                }
            });
        } catch (Exception e) {
            playTone();
        }
    }

    private void playTone() {
        Uri tone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (tone == null || !playUri(tone)) {
            handler.postDelayed(() -> finish(), 5000);
        }
    }

    private Notification buildNotification(String title, String text, boolean autoCancel) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, AdhanService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 2, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openPi)
                .setAutoCancel(autoCancel)
                .setOngoing(!autoCancel)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_media_pause, "إيقاف", stopPi).build())
                .build();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "تنبيهات الأذان",
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("إشعارات مواقيت الصلاة والأذان");
                nm.createNotificationChannel(ch);
            }
        }
    }

    /** Fallback if the foreground service cannot be started from background. */
    public static void postFallbackNotification(Context ctx, int prayer, boolean pre) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "تنبيهات الأذان",
                        NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            String name = PrayCalc.NAMES_AR[prayer];
            Intent open = new Intent(ctx, MainActivity.class);
            PendingIntent pi = PendingIntent.getActivity(ctx, 3, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, CHANNEL) : new Notification.Builder(ctx);
            Notification n = b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(pre ? "اقترب وقت " + name : "حان الآن وقت أذان " + name)
                    .setContentText(pre ? "استعد للصلاة" : "حان الآن وقت أذان " + name)
                    .setContentIntent(pi).setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setVisibility(Notification.VISIBILITY_PUBLIC).build();
            nm.notify(600 + prayer, n);
        } catch (Exception ignored) {}
    }

    private void finish() {
        if (finished) return;
        finished = true;
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            try { if (player.isPlaying()) player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        if (tts != null) {
            try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {}
            tts = null;
        }
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        finished = true;
        handler.removeCallbacksAndMessages(null);
        if (player != null) { try { player.release(); } catch (Exception ignored) {} }
        if (tts != null) { try { tts.shutdown(); } catch (Exception ignored) {} }
        super.onDestroy();
    }
}
