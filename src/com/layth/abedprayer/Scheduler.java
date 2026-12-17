package com.layth.abedprayer;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/** Schedules exact adhan alarms for today and tomorrow; re-armed daily, on boot, and after each alert. */
public final class Scheduler {
    private Scheduler() {}

    public static void scheduleAll(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        // cancel previous (request codes 100..111 main, 200..211 pre-alert, for 2 days x 6 prayers)
        for (int day = 0; day < 2; day++) {
            for (int i = 0; i < 6; i++) {
                am.cancel(pending(ctx, 100 + day * 10 + i, i, false));
                am.cancel(pending(ctx, 200 + day * 10 + i, i, true));
            }
        }
        if (!Prefs.master(ctx)) return;

        long now = System.currentTimeMillis();
        for (int day = 0; day < 2; day++) {
            Calendar date = Calendar.getInstance();
            date.add(Calendar.DAY_OF_MONTH, day);
            PrayCalc.Times times = PrayCalc.compute(date, Prefs.lat(ctx), Prefs.lon(ctx));
            for (int i = 0; i < 6; i++) {
                if (!Prefs.prayerEnabled(ctx, i)) continue;
                long at = millisFor(date, times.minutes[i]);
                if (at > now) setAlarm(ctx, am, at, pending(ctx, 100 + day * 10 + i, i, false));
                int pre = Prefs.preAlert(ctx);
                if (pre > 0) {
                    long preAt = at - pre * 60000L;
                    if (preAt > now) setAlarm(ctx, am, preAt, pending(ctx, 200 + day * 10 + i, i, true));
                }
            }
        }
        // Daily re-arm shortly after midnight so the schedule rolls forward even if no alert fires.
        Calendar midnight = Calendar.getInstance();
        midnight.add(Calendar.DAY_OF_MONTH, 1);
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 5);
        midnight.set(Calendar.SECOND, 0);
        Intent rearm = new Intent(ctx, AdhanReceiver.class).setAction("com.layth.abedprayer.REARM");
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 999, rearm,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAlarm(ctx, am, midnight.getTimeInMillis(), pi);
    }

    private static long millisFor(Calendar date, double minutes) {
        Calendar c = (Calendar) date.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis() + Math.round(minutes) * 60000L;
    }

    private static PendingIntent pending(Context ctx, int code, int prayer, boolean pre) {
        Intent intent = new Intent(ctx, AdhanReceiver.class)
                .setAction(pre ? "com.layth.abedprayer.PREALERT" : "com.layth.abedprayer.ADHAN")
                .putExtra("prayer", prayer);
        return PendingIntent.getBroadcast(ctx, code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setAlarm(Context ctx, AlarmManager am, long at, PendingIntent pi) {
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        if (exact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            // Fallback until user grants exact-alarm permission in Settings.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    public static boolean exactAlarmsAllowed(Context ctx) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }
}
