package com.layth.abedprayer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.icu.util.IslamicCalendar;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView countdownView;
    private TextView locationView;
    private TextView dateView;
    private LinearLayout timesBox;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;

    private static final String[][] CITIES = {
            {"كالغاري", "51.0447", "-114.0719"},
            {"بغداد", "33.3152", "44.3661"},
            {"النجف الأشرف", "31.9959", "44.3148"},
            {"كربلاء المقدسة", "32.6160", "44.0249"},
            {"مشهد", "36.2605", "59.6168"},
            {"قم", "34.6416", "50.8746"},
            {"طهران", "35.6892", "51.3890"},
            {"مكة المكرمة", "21.4225", "39.8262"},
            {"المدينة المنورة", "24.4672", "39.6111"},
            {"تورنتو", "43.6532", "-79.3832"},
            {"لندن", "51.5074", "-0.1278"},
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.column(this);
        scroll.addView(root);

        root.addView(Ui.text(this, "الصلاة والقرآن الشيعي", 30, Ui.ACCENT, true));
        dateView = Ui.text(this, "", 17, Ui.MUTED, false);
        root.addView(dateView);
        locationView = Ui.text(this, "", 17, Ui.TEXT, false);
        root.addView(locationView);
        countdownView = Ui.text(this, "", 22, Ui.GREEN, true);
        countdownView.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        root.addView(countdownView);

        timesBox = new LinearLayout(this);
        timesBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(timesBox);

        Button continueBtn = Ui.button(this, "📖 متابعة القراءة");
        continueBtn.setOnClickListener(v -> {
            int surah = Prefs.get(this).getInt("last_surah", 0);
            if (surah == 0) {
                startActivity(new Intent(this, QuranActivity.class));
            } else {
                Intent i = new Intent(this, ReaderActivity.class);
                i.putExtra("surah", surah);
                i.putExtra("ayah", Prefs.get(this).getInt("last_ayah", 1));
                startActivity(i);
            }
        });
        root.addView(continueBtn);

        Button quranBtn = Ui.button(this, "المصحف الشريف");
        quranBtn.setOnClickListener(v -> startActivity(new Intent(this, QuranActivity.class)));
        root.addView(quranBtn);

        Button qiblaBtn = Ui.button(this, "🧭 اتجاه القبلة");
        qiblaBtn.setOnClickListener(v -> startActivity(new Intent(this, QiblaActivity.class)));
        root.addView(qiblaBtn);

        Button settingsBtn = Ui.button(this, "⚙ إعدادات الأذان والتنبيه");
        settingsBtn.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        root.addView(settingsBtn);

        Button gpsBtn = Ui.button(this, "📍 استخدام موقعي الحالي (GPS)");
        gpsBtn.setOnClickListener(v -> requestLocation());
        root.addView(gpsBtn);

        Button cityBtn = Ui.button(this, "اختيار مدينة / إدخال إحداثيات");
        cityBtn.setOnClickListener(v -> showCityDialog());
        root.addView(cityBtn);

        TextView note = Ui.text(this,
                "المواقيت على المذهب الجعفري (معهد الجيوفيزياء – جامعة طهران)، تُحسب على الجهاز دون إنترنت.",
                14, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 12), 0, 0);
        root.addView(note);

        setContentView(scroll);
        Ui.applySystemInsets(scroll);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }
        Scheduler.scheduleAll(this);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        ticker = new Runnable() {
            @Override public void run() {
                refresh();
                handler.postDelayed(this, 20000);
            }
        };
        handler.postDelayed(ticker, 20000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ticker != null) handler.removeCallbacks(ticker);
    }

    private void refresh() {
        Calendar now = Calendar.getInstance();
        // Hijri date via framework ICU Islamic calendar.
        String hijri = "";
        try {
            IslamicCalendar ic = new IslamicCalendar();
            ic.setTimeInMillis(now.getTimeInMillis());
            String[] months = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
                    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
            hijri = ic.get(Calendar.DAY_OF_MONTH) + " " + months[ic.get(Calendar.MONTH)]
                    + " " + ic.get(Calendar.YEAR) + " هـ";
        } catch (Exception ignored) {}
        String greg = String.format(Locale.US, "%04d-%02d-%02d",
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        dateView.setText(hijri + "  •  " + greg);
        locationView.setText("📍 " + Prefs.city(this) + "  (" +
                String.format(Locale.US, "%.4f, %.4f", Prefs.lat(this), Prefs.lon(this)) + ")");

        PrayCalc.Times today = PrayCalc.compute(now, Prefs.lat(this), Prefs.lon(this));
        double nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                + now.get(Calendar.SECOND) / 60.0;

        int next = -1;
        double nextMin = 0;
        for (int i = 0; i < 6; i++) {
            if (today.minutes[i] > nowMin) { next = i; nextMin = today.minutes[i]; break; }
        }
        String nextName;
        double diff;
        if (next >= 0) {
            nextName = PrayCalc.NAMES_AR[next];
            diff = nextMin - nowMin;
        } else {
            Calendar tomorrow = (Calendar) now.clone();
            tomorrow.add(Calendar.DAY_OF_MONTH, 1);
            PrayCalc.Times tm = PrayCalc.compute(tomorrow, Prefs.lat(this), Prefs.lon(this));
            next = PrayCalc.FAJR;
            nextName = PrayCalc.NAMES_AR[PrayCalc.FAJR] + " (غداً)";
            diff = (tm.minutes[PrayCalc.FAJR] + 1440) - nowMin;
        }
        int h = (int) (diff / 60), m = (int) Math.round(diff % 60);
        if (m == 60) { h++; m = 0; }
        countdownView.setText("الصلاة القادمة: " + nextName + "  •  بعد " +
                (h > 0 ? h + " ساعة و " : "") + m + " دقيقة");

        timesBox.removeAllViews();
        for (int i = 0; i < 6; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            boolean isNext = (i == next && today.minutes[i] > nowMin);
            row.setBackgroundColor(isNext ? Color.parseColor("#274435") : Ui.CARD);
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            row.setLayoutParams(lp);

            TextView name = Ui.text(this, PrayCalc.NAMES_AR[i] + (isNext ? "  ◀" : ""), 21,
                    isNext ? Ui.ACCENT : Ui.TEXT, true);
            name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView time = Ui.text(this, PrayCalc.format(today.minutes[i]), 21,
                    isNext ? Ui.ACCENT : Ui.TEXT, true);
            time.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            row.addView(name);
            row.addView(time);
            timesBox.addView(row);
        }
        TextView midnight = Ui.text(this,
                "منتصف الليل الشرعي (الجعفري): " + PrayCalc.format(today.midnight)
                        + "   •   الغروب: " + PrayCalc.format(today.sunset),
                15, Ui.MUTED, false);
        midnight.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        timesBox.addView(midnight);

        if (!Scheduler.exactAlarmsAllowed(this)) {
            Button exactBtn = Ui.button(this, "⏰ السماح بالمنبّهات الدقيقة (لازم للأذان بوقته)");
            exactBtn.setOnClickListener(v -> {
                try {
                    Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(this, "افتح إعدادات التطبيق واسمح بالمنبهات الدقيقة", Toast.LENGTH_LONG).show();
                }
            });
            timesBox.addView(exactBtn);
        }
    }

    private void requestLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 11);
            return;
        }
        useLocation();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 11 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            useLocation();
        }
    }

    private void useLocation() {
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            Location best = null;
            for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                try {
                    Location l = lm.getLastKnownLocation(provider);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (SecurityException ignored) {}
            }
            if (best != null) {
                Prefs.setLocation(this, "موقعي الحالي", best.getLatitude(), best.getLongitude());
                Scheduler.scheduleAll(this);
                refresh();
                Toast.makeText(this, "تم تحديث الموقع", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "لا يوجد موقع محفوظ بعد — فعّل GPS وانتظر لحظات ثم حاول مجدداً، أو اختر مدينة",
                        Toast.LENGTH_LONG).show();
                try {
                    lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER,
                            new android.location.LocationListener() {
                                @Override public void onLocationChanged(Location loc) {
                                    Prefs.setLocation(MainActivity.this, "موقعي الحالي",
                                            loc.getLatitude(), loc.getLongitude());
                                    Scheduler.scheduleAll(MainActivity.this);
                                    refresh();
                                }
                                @Override public void onStatusChanged(String p, int st, Bundle e) {}
                                @Override public void onProviderEnabled(String p) {}
                                @Override public void onProviderDisabled(String p) {}
                            }, Looper.getMainLooper());
                } catch (Exception ignored) {}
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذّر الحصول على الموقع", Toast.LENGTH_SHORT).show();
        }
    }

    private void showCityDialog() {
        String[] names = new String[CITIES.length + 1];
        for (int i = 0; i < CITIES.length; i++) names[i] = CITIES[i][0];
        names[CITIES.length] = "إدخال إحداثيات يدوياً…";
        new AlertDialog.Builder(this)
                .setTitle("اختر المدينة")
                .setItems(names, (dialog, which) -> {
                    if (which < CITIES.length) {
                        Prefs.setLocation(this, CITIES[which][0],
                                Double.parseDouble(CITIES[which][1]),
                                Double.parseDouble(CITIES[which][2]));
                        Scheduler.scheduleAll(this);
                        refresh();
                    } else {
                        showManualDialog();
                    }
                })
                .show();
    }

    private void showManualDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        EditText latIn = new EditText(this);
        latIn.setHint("خط العرض (مثال 51.0447)");
        latIn.setText(String.valueOf(Prefs.lat(this)));
        EditText lonIn = new EditText(this);
        lonIn.setHint("خط الطول (مثال -114.0719)");
        lonIn.setText(String.valueOf(Prefs.lon(this)));
        box.addView(latIn);
        box.addView(lonIn);
        new AlertDialog.Builder(this)
                .setTitle("إحداثيات يدوية")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    try {
                        double la = Double.parseDouble(latIn.getText().toString().trim());
                        double lo = Double.parseDouble(lonIn.getText().toString().trim());
                        if (la < -90 || la > 90 || lo < -180 || lo > 180) throw new NumberFormatException();
                        Prefs.setLocation(this, "موقع يدوي", la, lo);
                        Scheduler.scheduleAll(this);
                        refresh();
                    } catch (Exception e) {
                        Toast.makeText(this, "إحداثيات غير صحيحة", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
