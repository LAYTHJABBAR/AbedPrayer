package com.layth.abedprayer;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * On-device prayer time calculation (PrayTimes astronomical algorithm)
 * with Institute of Geophysics, University of Tehran (Ja'fari/Shia) parameters:
 * Fajr 17.7 deg, Maghrib 4.5 deg, Isha 14 deg, Asr shadow factor 1.
 * Pure Java, no Android dependencies, works fully offline.
 */
public final class PrayCalc {
    public static final String[] NAMES_AR = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    public static final String[] NAMES_EN = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    // indices
    public static final int FAJR = 0, SUNRISE = 1, DHUHR = 2, ASR = 3, MAGHRIB = 4, ISHA = 5;

    private static final double FAJR_ANGLE = 17.7;
    private static final double MAGHRIB_ANGLE = 4.5;
    private static final double ISHA_ANGLE = 14.0;
    private static final double SUNRISE_ANGLE = 0.833;
    private static final double ASR_FACTOR = 1.0; // Ja'fari

    private PrayCalc() {}

    /** Result: minutes from local midnight for each prayer (may exceed 1440 / be <0 at extremes), plus Ja'fari midnight. */
    public static final class Times {
        public final double[] minutes = new double[6];
        public double midnight; // Ja'fari: midpoint Maghrib -> Fajr(next day)
        public double sunset;
    }

    public static Times compute(Calendar date, double lat, double lon) {
        TimeZone tz = date.getTimeZone();
        double tzHours = tz.getOffset(date.getTimeInMillis()) / 3600000.0;
        int y = date.get(Calendar.YEAR), m = date.get(Calendar.MONTH) + 1, d = date.get(Calendar.DAY_OF_MONTH);
        double jDate = julian(y, m, d) - lon / (15.0 * 24.0);

        // initial guesses (fraction of day), refined twice like PrayTimes
        double[] t = {5.0 / 24, 6.0 / 24, 12.0 / 24, 13.0 / 24, 18.0 / 24, 18.0 / 24};
        double[] r = new double[6];
        double sunset = 18;
        for (int iter = 0; iter < 2; iter++) {
            r[FAJR] = sunAngleTime(jDate, FAJR_ANGLE, t[FAJR], lat, true);
            r[SUNRISE] = sunAngleTime(jDate, SUNRISE_ANGLE, t[SUNRISE], lat, true);
            r[DHUHR] = midDay(jDate, t[DHUHR]);
            r[ASR] = asrTime(jDate, t[ASR], lat);
            sunset = sunAngleTime(jDate, SUNRISE_ANGLE, t[MAGHRIB], lat, false);
            r[MAGHRIB] = sunAngleTime(jDate, MAGHRIB_ANGLE, t[MAGHRIB], lat, false);
            r[ISHA] = sunAngleTime(jDate, ISHA_ANGLE, t[ISHA], lat, false);
            for (int i = 0; i < 6; i++) t[i] = r[i] / 24.0;
        }

        double adjust = tzHours - lon / 15.0;
        Times out = new Times();
        for (int i = 0; i < 6; i++) out.minutes[i] = (r[i] + adjust) * 60.0;
        out.sunset = (sunset + adjust) * 60.0;

        // High-latitude adjustment (angle-based portion of night), as PrayTimes/Aladhan do.
        double night = 24.0 - (out.sunset - out.minutes[SUNRISE]) / 60.0; // hours
        if (Double.isNaN(out.minutes[FAJR]) || (out.minutes[SUNRISE] - out.minutes[FAJR]) / 60.0 > FAJR_ANGLE / 60.0 * night) {
            out.minutes[FAJR] = out.minutes[SUNRISE] - FAJR_ANGLE / 60.0 * night * 60.0;
        }
        if (Double.isNaN(out.minutes[ISHA]) || (out.minutes[ISHA] - out.sunset) / 60.0 > ISHA_ANGLE / 60.0 * night) {
            out.minutes[ISHA] = out.sunset + ISHA_ANGLE / 60.0 * night * 60.0;
        }
        if (Double.isNaN(out.minutes[MAGHRIB]) || (out.minutes[MAGHRIB] - out.sunset) / 60.0 > MAGHRIB_ANGLE / 60.0 * night) {
            out.minutes[MAGHRIB] = out.sunset + MAGHRIB_ANGLE / 60.0 * night * 60.0;
        }

        // Ja'fari midnight: midpoint between Maghrib and next Fajr.
        Calendar next = (Calendar) date.clone();
        next.add(Calendar.DAY_OF_MONTH, 1);
        double nextFajr = computeFajrOnly(next, lat, lon);
        double span = (nextFajr + 1440.0) - out.minutes[MAGHRIB];
        out.midnight = out.minutes[MAGHRIB] + span / 2.0;
        return out;
    }

    private static double computeFajrOnly(Calendar date, double lat, double lon) {
        // Avoid recursion into midnight: recompute fajr with same method, no midnight.
        TimeZone tz = date.getTimeZone();
        double tzHours = tz.getOffset(date.getTimeInMillis()) / 3600000.0;
        int y = date.get(Calendar.YEAR), m = date.get(Calendar.MONTH) + 1, d = date.get(Calendar.DAY_OF_MONTH);
        double jDate = julian(y, m, d) - lon / (15.0 * 24.0);
        double fajr = sunAngleTime(jDate, FAJR_ANGLE, 5.0 / 24, lat, true);
        fajr = sunAngleTime(jDate, FAJR_ANGLE, fajr / 24.0, lat, true);
        double sunrise = sunAngleTime(jDate, SUNRISE_ANGLE, 6.0 / 24, lat, true);
        double sunset = sunAngleTime(jDate, SUNRISE_ANGLE, 18.0 / 24, lat, false);
        double adjust = tzHours - lon / 15.0;
        double fajrMin = (fajr + adjust) * 60.0;
        double sunriseMin = (sunrise + adjust) * 60.0;
        double sunsetMin = (sunset + adjust) * 60.0;
        double night = 24.0 - (sunsetMin - sunriseMin) / 60.0;
        if (Double.isNaN(fajrMin) || (sunriseMin - fajrMin) / 60.0 > FAJR_ANGLE / 60.0 * night) {
            fajrMin = sunriseMin - FAJR_ANGLE / 60.0 * night * 60.0;
        }
        return fajrMin;
    }

    private static double julian(int y, int m, int d) {
        if (m <= 2) { y -= 1; m += 12; }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    /** Returns {declinationDeg, equationOfTimeHours}. */
    private static double[] sunPosition(double jd) {
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * sin(g) + 0.020 * sin(2 * g));
        double e = 23.439 - 0.00000036 * d;
        double ra = Math.atan2(cos(e) * sin(l), cos(l)) / 15.0; // hours, in degrees-> /15 after rad2deg below
        ra = fixHour(Math.toDegrees(Math.atan2(cos(e) * sin(l), cos(l))) / 15.0);
        double decl = Math.toDegrees(Math.asin(sin(e) * sin(l)));
        double eqt = q / 15.0 - ra;
        return new double[]{decl, eqt};
    }

    private static double midDay(double jDate, double t) {
        double eqt = sunPosition(jDate + t)[1];
        return fixHour(12.0 - eqt);
    }

    private static double sunAngleTime(double jDate, double angle, double t, double lat, boolean morning) {
        double[] sp = sunPosition(jDate + t);
        double decl = sp[0];
        double noon = fixHour(12.0 - sp[1]);
        double cosH = (-sin(angle) - sin(decl) * sin(lat)) / (cos(decl) * cos(lat));
        if (cosH < -1 || cosH > 1) return Double.NaN;
        double h = Math.toDegrees(Math.acos(cosH)) / 15.0;
        return morning ? noon - h : noon + h;
    }

    private static double asrTime(double jDate, double t, double lat) {
        double decl = sunPosition(jDate + t)[0];
        double angle = -Math.toDegrees(Math.atan(1.0 / (ASR_FACTOR + Math.tan(Math.toRadians(Math.abs(lat - decl))))));
        return sunAngleTime(jDate, angle, t, lat, false);
    }

    /** Qibla bearing in degrees clockwise from true north. */
    public static double qiblaBearing(double lat, double lon) {
        double kaabaLat = 21.4225, kaabaLon = 39.8262;
        double dLon = Math.toRadians(kaabaLon - lon);
        double y = Math.sin(dLon);
        double x = Math.cos(Math.toRadians(lat)) * Math.tan(Math.toRadians(kaabaLat))
                - Math.sin(Math.toRadians(lat)) * Math.cos(dLon);
        double bearing = Math.toDegrees(Math.atan2(y, x));
        return (bearing + 360.0) % 360.0;
    }

    public static String format(double minutes) {
        long total = Math.round(minutes);
        total = ((total % 1440) + 1440) % 1440;
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    private static double sin(double deg) { return Math.sin(Math.toRadians(deg)); }
    private static double cos(double deg) { return Math.cos(Math.toRadians(deg)); }
    private static double fixAngle(double a) { a = a % 360.0; return a < 0 ? a + 360.0 : a; }
    private static double fixHour(double h) { h = h % 24.0; return h < 0 ? h + 24.0 : h; }
}
