package com.layth.abedprayer;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {
    private static final int REQ_AUDIO = 42;
    private int pickingFor = -2; // -1 = all prayers, 0..5 = specific prayer
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        build();
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        root = Ui.column(this);
        scroll.addView(root);
        SharedPreferences prefs = Prefs.get(this);

        root.addView(Ui.text(this, "إعدادات الأذان", 28, Ui.ACCENT, true));

        Switch master = new Switch(this);
        master.setText("تفعيل تنبيهات الأذان");
        master.setTextSize(19);
        master.setTextColor(Ui.TEXT);
        master.setChecked(Prefs.master(this));
        master.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        master.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        master.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean("master", checked).apply();
            Scheduler.scheduleAll(this);
        });
        root.addView(master);

        root.addView(Ui.text(this, "تنبيه لكل صلاة:", 18, Ui.MUTED, true));
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            Switch sw = new Switch(this);
            sw.setText(PrayCalc.NAMES_AR[i]);
            sw.setTextSize(19);
            sw.setTextColor(Ui.TEXT);
            sw.setChecked(Prefs.prayerEnabled(this, i));
            sw.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            sw.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            sw.setOnCheckedChangeListener((b, checked) -> {
                prefs.edit().putBoolean("prayer_" + idx, checked).apply();
                Scheduler.scheduleAll(this);
            });
            root.addView(sw);
        }

        root.addView(Ui.text(this, "تنبيه مسبق قبل الأذان:", 18, Ui.MUTED, true));
        LinearLayout preRow = new LinearLayout(this);
        preRow.setOrientation(LinearLayout.HORIZONTAL);
        preRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int[] options = {0, 5, 10};
        String[] labels = {"بدون", "5 دقائق", "10 دقائق"};
        for (int k = 0; k < options.length; k++) {
            final int val = options[k];
            Button b = Ui.button(this, labels[k] + (Prefs.preAlert(this) == val ? " ✓" : ""));
            b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            b.setOnClickListener(v -> {
                prefs.edit().putInt("prealert", val).apply();
                Scheduler.scheduleAll(this);
                build();
            });
            preRow.addView(b);
        }
        root.addView(preRow);

        root.addView(Ui.text(this, "صوت الأذان", 22, Ui.ACCENT, true));
        root.addView(Ui.text(this,
                "الافتراضي: إعلان صوتي «حان الآن وقت أذان …» بصوت الجهاز العربي إن توفّر، وإلا نغمة التنبيه.\n" +
                "أو اختر ملف أذان من جهازك — يُشغَّل كاملاً حتى والشاشة مغلقة.",
                15, Ui.MUTED, false));

        String allUri = prefs.getString("audio_all", null);
        root.addView(Ui.text(this, allUri == null
                ? "الصوت الحالي لكل الصلوات: الافتراضي"
                : "الصوت الحالي لكل الصلوات: ملف مخصص ✓", 17, Ui.TEXT, false));

        Button pickAll = Ui.button(this, "🎵 اختيار ملف أذان لكل الصلوات");
        pickAll.setOnClickListener(v -> pickAudio(-1));
        root.addView(pickAll);

        if (allUri != null) {
            Button clearAll = Ui.button(this, "إزالة الملف المخصص (عودة للافتراضي)");
            clearAll.setOnClickListener(v -> {
                prefs.edit().remove("audio_all").apply();
                build();
            });
            root.addView(clearAll);
        }

        root.addView(Ui.text(this, "صوت مخصص لصلاة معيّنة (اختياري):", 18, Ui.MUTED, true));
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            boolean has = prefs.getString("audio_" + i, null) != null;
            Button b = Ui.button(this, PrayCalc.NAMES_AR[i] + (has ? " — ملف مخصص ✓ (اضغط للتغيير)" : " — اختيار ملف"));
            b.setOnClickListener(v -> pickAudio(idx));
            root.addView(b);
            if (has) {
                Button clear = Ui.button(this, "إزالة صوت " + PrayCalc.NAMES_AR[i] + " المخصص");
                clear.setOnClickListener(v -> {
                    prefs.edit().remove("audio_" + idx).apply();
                    build();
                });
                root.addView(clear);
            }
        }

        Button preview = Ui.button(this, "▶ تجربة صوت الأذان الآن (المغرب)");
        preview.setOnClickListener(v -> {
            Intent svc = new Intent(this, AdhanService.class)
                    .putExtra("prayer", PrayCalc.MAGHRIB)
                    .putExtra("preview", true);
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
            else startService(svc);
            Toast.makeText(this, "جارٍ التشغيل — أوقفه من الإشعار", Toast.LENGTH_SHORT).show();
        });
        root.addView(preview);

        TextView hint = Ui.text(this,
                "لضمان وصول الأذان بوقته: اسمح بالإشعارات والمنبّهات الدقيقة، واستثنِ التطبيق من توفير البطارية إن لزم.",
                14, Ui.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        root.addView(hint);

        setContentView(scroll);
        Ui.applySystemInsets(scroll);
    }

    private void pickAudio(int forPrayer) {
        pickingFor = forPrayer;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        try {
            startActivityForResult(intent, REQ_AUDIO);
        } catch (Exception e) {
            Toast.makeText(this, "لا يوجد تطبيق لاختيار الملفات", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_AUDIO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            String key = pickingFor == -1 ? "audio_all" : "audio_" + pickingFor;
            Prefs.get(this).edit().putString(key, uri.toString()).apply();
            Toast.makeText(this, "تم حفظ صوت الأذان ✓", Toast.LENGTH_SHORT).show();
            build();
        }
    }
}
