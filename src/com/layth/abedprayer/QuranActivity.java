package com.layth.abedprayer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class QuranActivity extends Activity {
    private List<QuranData.Surah> all;
    private List<QuranData.Surah> shown;
    private SurahAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        all = QuranData.load(this);
        shown = new ArrayList<>(all);

        LinearLayout root = Ui.column(this);
        root.addView(Ui.text(this, "المصحف الشريف", 28, Ui.ACCENT, true));
        root.addView(Ui.text(this, "بالرسم العثماني — يعمل دون إنترنت", 15, Ui.MUTED, false));

        int lastSurah = Prefs.get(this).getInt("last_surah", 0);
        if (lastSurah > 0) {
            QuranData.Surah s = QuranData.byNumber(this, lastSurah);
            int lastAyah = Prefs.get(this).getInt("last_ayah", 1);
            Button cont = Ui.button(this, "📖 متابعة القراءة: " +
                    (s != null ? s.nameAr : "") + " — الآية " + Ui.arabicDigits(lastAyah));
            cont.setOnClickListener(v -> {
                Intent i = new Intent(this, ReaderActivity.class);
                i.putExtra("surah", lastSurah);
                i.putExtra("ayah", lastAyah);
                startActivity(i);
            });
            root.addView(cont);
        }

        EditText search = new EditText(this);
        search.setHint("ابحث عن سورة…");
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(search);

        ListView list = new ListView(this);
        list.setBackgroundColor(Ui.BG);
        list.setDividerHeight(Ui.dp(this, 1));
        adapter = new SurahAdapter();
        list.setAdapter(adapter);
        list.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        list.setOnItemClickListener((parent, view, position, id) -> {
            QuranData.Surah s = shown.get(position);
            Intent i = new Intent(this, ReaderActivity.class);
            i.putExtra("surah", s.number);
            i.putExtra("ayah", 1);
            startActivity(i);
        });
        root.addView(list);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                String q = e.toString().trim();
                shown.clear();
                for (QuranData.Surah surah : all) {
                    if (q.isEmpty() || surah.nameAr.contains(q)
                            || surah.nameEn.toLowerCase().contains(q.toLowerCase())
                            || String.valueOf(surah.number).equals(q)) {
                        shown.add(surah);
                    }
                }
                adapter.notifyDataSetChanged();
            }
        });

        if (all.isEmpty()) {
            root.addView(Ui.text(this, "تعذّر تحميل نص المصحف", 18, Ui.TEXT, false));
        }
        setContentView(root);
        Ui.applySystemInsets(root);
    }

    private class SurahAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int pos) { return shown.get(pos); }
        @Override public long getItemId(int pos) { return shown.get(pos).number; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            QuranData.Surah s = shown.get(pos);
            LinearLayout row = new LinearLayout(QuranActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setBackgroundColor(Ui.CARD);
            row.setPadding(Ui.dp(QuranActivity.this, 16), Ui.dp(QuranActivity.this, 12),
                    Ui.dp(QuranActivity.this, 16), Ui.dp(QuranActivity.this, 12));

            TextView num = Ui.text(QuranActivity.this, Ui.arabicDigits(s.number), 18, Ui.ACCENT, true);
            num.setPadding(Ui.dp(QuranActivity.this, 12), 0, Ui.dp(QuranActivity.this, 12), 0);
            TextView name = Ui.text(QuranActivity.this, s.nameAr, 21, Ui.TEXT, true);
            name.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            String rev = "Meccan".equals(s.revelation) ? "مكية" : "مدنية";
            TextView meta = Ui.text(QuranActivity.this,
                    rev + " • " + Ui.arabicDigits(s.ayahs.size()) + " آية", 15, Ui.MUTED, false);
            row.addView(num);
            row.addView(name);
            row.addView(meta);
            return row;
        }
    }
}
