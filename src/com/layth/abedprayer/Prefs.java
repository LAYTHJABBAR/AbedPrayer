package com.layth.abedprayer;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private Prefs() {}
    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences("abedprayer", Context.MODE_PRIVATE);
    }
    public static double lat(Context c) { return Double.longBitsToDouble(get(c).getLong("lat", Double.doubleToLongBits(51.0447))); }
    public static double lon(Context c) { return Double.longBitsToDouble(get(c).getLong("lon", Double.doubleToLongBits(-114.0719))); }
    public static String city(Context c) { return get(c).getString("city", "كالغاري"); }
    public static void setLocation(Context c, String city, double lat, double lon) {
        get(c).edit().putString("city", city)
            .putLong("lat", Double.doubleToLongBits(lat))
            .putLong("lon", Double.doubleToLongBits(lon)).apply();
    }
    public static boolean master(Context c) { return get(c).getBoolean("master", true); }
    public static boolean prayerEnabled(Context c, int i) {
        return get(c).getBoolean("prayer_" + i, i != PrayCalc.SUNRISE);
    }
    public static int preAlert(Context c) { return get(c).getInt("prealert", 0); }
    public static String audioUri(Context c, int prayer) {
        String per = get(c).getString("audio_" + prayer, null);
        if (per != null) return per;
        return get(c).getString("audio_all", null);
    }
}
