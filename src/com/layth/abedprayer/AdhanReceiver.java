package com.layth.abedprayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AdhanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if ("com.layth.abedprayer.REARM".equals(action)) {
            Scheduler.scheduleAll(context);
            return;
        }
        int prayer = intent.getIntExtra("prayer", PrayCalc.MAGHRIB);
        boolean pre = "com.layth.abedprayer.PREALERT".equals(action);
        Intent svc = new Intent(context, AdhanService.class)
                .putExtra("prayer", prayer)
                .putExtra("pre", pre);
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc);
            else context.startService(svc);
        } catch (Exception e) {
            // Android may restrict foreground-service starts from background on some
            // versions/OEMs: at minimum post a high-priority notification.
            AdhanService.postFallbackNotification(context, prayer, pre);
        }
        Scheduler.scheduleAll(context);
    }
}
