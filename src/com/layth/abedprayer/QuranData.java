package com.layth.abedprayer;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Offline Quran text (Uthmani script) bundled in assets/quran_uthmani.txt.
 * Source: AlQuran Cloud API, edition "quran-uthmani" (Tanzil Uthmani text).
 * 114 surahs, 6236 ayahs — verified at build time.
 */
public final class QuranData {
    public static final class Surah {
        public int number;
        public String nameAr;
        public String nameEn;
        public String revelation; // Meccan / Medinan
        public final List<String> ayahs = new ArrayList<>();
    }

    private static List<Surah> cache;

    private QuranData() {}

    public static synchronized List<Surah> load(Context ctx) {
        if (cache != null) return cache;
        List<Surah> surahs = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("quran_uthmani.txt"), StandardCharsets.UTF_8))) {
            String line;
            Surah current = null;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("#")) {
                    String[] parts = line.substring(1).split("\\|", -1);
                    current = new Surah();
                    current.number = Integer.parseInt(parts[0]);
                    current.nameAr = parts[1];
                    current.nameEn = parts[2];
                    current.revelation = parts[3];
                    surahs.add(current);
                } else if (current != null && !line.trim().isEmpty()) {
                    current.ayahs.add(line.trim());
                }
            }
        } catch (Exception e) {
            // Leave empty; UI shows an error state.
        }
        cache = surahs;
        return cache;
    }

    public static Surah byNumber(Context ctx, int number) {
        for (Surah s : load(ctx)) if (s.number == number) return s;
        return null;
    }
}
