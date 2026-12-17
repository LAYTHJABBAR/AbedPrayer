package com.layth.abedprayer;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

public class QiblaActivity extends Activity implements SensorEventListener {
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private Sensor accelSensor;
    private Sensor magSensor;
    private final float[] accel = new float[3];
    private final float[] mag = new float[3];
    private boolean haveAccel, haveMag;
    private double azimuth = Double.NaN; // degrees from north, device heading
    private double qibla;
    private CompassView compass;
    private TextView info;
    private boolean wasAligned;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        qibla = PrayCalc.qiblaBearing(Prefs.lat(this), Prefs.lon(this));

        LinearLayout root = Ui.column(this);
        root.addView(Ui.text(this, "اتجاه القبلة 🕋", 28, Ui.ACCENT, true));
        root.addView(Ui.text(this, "من " + Prefs.city(this) + ": زاوية القبلة " +
                String.format(Locale.US, "%.1f°", qibla) + " من الشمال", 18, Ui.TEXT, false));

        compass = new CompassView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 360));
        compass.setLayoutParams(lp);
        root.addView(compass);

        info = Ui.text(this, "", 19, Ui.GREEN, true);
        root.addView(info);
        root.addView(Ui.text(this,
                "أدر الهاتف حتى يصبح سهم الكعبة في الأعلى ويتحوّل لونه للأخضر.\n" +
                "إذا بدت البوصلة غير دقيقة، حرّك الهاتف على شكل رقم 8 لمعايرتها، وابتعد عن المعادن والمغناطيس.",
                15, Ui.MUTED, false));
        setContentView(root);
        Ui.applySystemInsets(root);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        }
        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            info.setText("لا توجد بوصلة في هذا الجهاز — زاوية القبلة الثابتة: " +
                    String.format(Locale.US, "%.1f°", qibla) + " من الشمال باتجاه عقارب الساعة");
            compass.setAzimuth(0);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null) {
            if (rotationSensor != null) {
                sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
            } else {
                if (accelSensor != null) sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_UI);
                if (magSensor != null) sensorManager.registerListener(this, magSensor, SensorManager.SENSOR_DELAY_UI);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) sensorManager.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float[] r = new float[9];
        boolean ok = false;
        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(r, event.values);
            ok = true;
        } else if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            System.arraycopy(event.values, 0, accel, 0, 3);
            haveAccel = true;
        } else if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            System.arraycopy(event.values, 0, mag, 0, 3);
            haveMag = true;
        }
        if (!ok && haveAccel && haveMag) {
            ok = SensorManager.getRotationMatrix(r, null, accel, mag);
        }
        if (!ok) return;
        float[] orientation = new float[3];
        SensorManager.getOrientation(r, orientation);
        double heading = (Math.toDegrees(orientation[0]) + 360) % 360;
        if (Double.isNaN(azimuth)) azimuth = heading;
        // Smooth, handling wrap-around.
        double diff = ((heading - azimuth + 540) % 360) - 180;
        azimuth = (azimuth + diff * 0.25 + 360) % 360;
        compass.setAzimuth(azimuth);

        double delta = Math.abs(((qibla - azimuth + 540) % 360) - 180);
        boolean aligned = delta <= 3;
        if (aligned) {
            info.setText("✓ أنت باتجاه القبلة الآن");
            if (!wasAligned) {
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v != null) v.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } else {
            double turn = ((qibla - azimuth + 540) % 360) - 180;
            info.setText("اتجاه هاتفك: " + String.format(Locale.US, "%.0f°", azimuth)
                    + "  •  أدر " + String.format(Locale.US, "%.0f°", Math.abs(turn))
                    + (turn > 0 ? " يميناً" : " يساراً"));
        }
        wasAligned = aligned;
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private class CompassView extends View {
        private double az;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CompassView(Context c) { super(c); }

        void setAzimuth(double a) { az = a; invalidate(); }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float radius = Math.min(cx, cy) - Ui.dp(getContext(), 16);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 3));
            paint.setColor(Ui.ACCENT);
            canvas.drawCircle(cx, cy, radius, paint);

            double delta = Math.abs(((qibla - az + 540) % 360) - 180);
            boolean aligned = delta <= 3;

            canvas.save();
            canvas.rotate((float) -az, cx, cy);
            // Cardinal points
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(Ui.dp(getContext(), 22));
            String[] dirs = {"ش", "ق", "ج", "غ"};
            for (int i = 0; i < 4; i++) {
                double ang = Math.toRadians(i * 90 - 90);
                float x = cx + (float) Math.cos(ang) * (radius - Ui.dp(getContext(), 28));
                float y = cy + (float) Math.sin(ang) * (radius - Ui.dp(getContext(), 28)) + Ui.dp(getContext(), 8);
                paint.setColor(i == 0 ? Color.RED : Ui.MUTED);
                canvas.drawText(dirs[i], x, y, paint);
            }
            // Tick marks every 30 degrees
            paint.setStrokeWidth(Ui.dp(getContext(), 2));
            paint.setColor(Ui.MUTED);
            for (int i = 0; i < 12; i++) {
                double ang = Math.toRadians(i * 30 - 90);
                float x1 = cx + (float) Math.cos(ang) * (radius - Ui.dp(getContext(), 10));
                float y1 = cy + (float) Math.sin(ang) * (radius - Ui.dp(getContext(), 10));
                float x2 = cx + (float) Math.cos(ang) * radius;
                float y2 = cy + (float) Math.sin(ang) * radius;
                canvas.drawLine(x1, y1, x2, y2, paint);
            }
            // Qibla arrow at bearing
            canvas.save();
            canvas.rotate((float) qibla, cx, cy);
            paint.setColor(aligned ? Ui.GREEN : Ui.ACCENT);
            paint.setStrokeWidth(Ui.dp(getContext(), 6));
            canvas.drawLine(cx, cy, cx, cy - radius + Ui.dp(getContext(), 44), paint);
            // Kaaba marker (black square with gold band)
            float ks = Ui.dp(getContext(), 17);
            float ky = cy - radius + Ui.dp(getContext(), 26);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            canvas.drawRect(cx - ks, ky - ks, cx + ks, ky + ks, paint);
            paint.setColor(Ui.ACCENT);
            canvas.drawRect(cx - ks, ky - ks / 2, cx + ks, ky - ks / 4, paint);
            canvas.restore();
            canvas.restore();

            // Fixed top marker (device forward)
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(aligned ? Ui.GREEN : Color.WHITE);
            float my = cy - radius - Ui.dp(getContext(), 2);
            android.graphics.Path tri = new android.graphics.Path();
            tri.moveTo(cx, my + Ui.dp(getContext(), 16));
            tri.lineTo(cx - Ui.dp(getContext(), 10), my);
            tri.lineTo(cx + Ui.dp(getContext(), 10), my);
            tri.close();
            canvas.drawPath(tri, paint);
            paint.setColor(Ui.TEXT);
            canvas.drawCircle(cx, cy, Ui.dp(getContext(), 6), paint);
        }
    }
}
