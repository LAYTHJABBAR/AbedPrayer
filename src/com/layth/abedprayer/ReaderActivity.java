package com.layth.abedprayer;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

public class ReaderActivity extends Activity {
    private QuranData.Surah surah;
    private ListView list;
    private AyahAdapter adapter;
    private Typeface quranFont;
    private float fontSp;
    private int currentAyah = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int number = getIntent().getIntExtra("surah", 1);
        int startAyah = getIntent().getIntExtra("ayah", 1);
        surah = QuranData.byNumber(this, number);
        fontSp = Prefs.get(this).getFloat("quran_font_sp", 28f);
        try {
            quranFont = Typeface.createFromAsset(getAssets(), "AmiriQuran.ttf");
        } catch (Exception e) {
            quranFont = Typeface.DEFAULT;
        }

        LinearLayout root = Ui.column(this);
        if (surah == null) {
            root.addView(Ui.text(this, "تعذّر تحميل السورة", 20, Ui.TEXT, false));
            setContentView(root);
        Ui.applySystemInsets(root);
            return;
        }
        TextView title = Ui.text(this, surah.nameAr, 30, Ui.ACCENT, true);
        title.setTypeface(quranFont);
        root.addView(title);
        String rev = "Meccan".equals(surah.revelation) ? "مكية" : "مدنية";
        root.addView(Ui.text(this, rev + " • " + Ui.arabicDigits(surah.ayahs.size()) + " آية",
                15, Ui.MUTED, false));

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button smaller = Ui.button(this, "أ−");
        smaller.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        smaller.setOnClickListener(v -> setFont(fontSp - 2));
        Button bigger = Ui.button(this, "أ+");
        bigger.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bigger.setOnClickListener(v -> setFont(fontSp + 2));
        Button bookmark = Ui.button(this, "🔖 علامة هنا");
        bookmark.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2));
        bookmark.setOnClickListener(v -> {
            savePosition(currentAyah);
            Toast.makeText(this, "حُفظت العلامة عند الآية " + Ui.arabicDigits(currentAyah),
                    Toast.LENGTH_SHORT).show();
        });
        controls.addView(bigger);
        controls.addView(smaller);
        controls.addView(bookmark);
        root.addView(controls);

        list = new ListView(this);
        list.setBackgroundColor(Ui.BG);
        list.setDivider(null);
        adapter = new AyahAdapter();
        list.setAdapter(adapter);
        list.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView view, int state) {}
            @Override
            public void onScroll(AbsListView view, int first, int visible, int total) {
                currentAyah = first + 1;
                savePosition(currentAyah);
            }
        });
        root.addView(list);
        setContentView(root);
        Ui.applySystemInsets(root);

        if (startAyah > 1) {
            list.post(() -> list.setSelection(Math.min(startAyah - 1, surah.ayahs.size() - 1)));
        }
        savePosition(Math.max(1, startAyah));
    }

    private void setFont(float sp) {
        fontSp = Math.max(18f, Math.min(48f, sp));
        Prefs.get(this).edit().putFloat("quran_font_sp", fontSp).apply();
        adapter.notifyDataSetChanged();
    }

    private void savePosition(int ayah) {
        if (surah == null) return;
        Prefs.get(this).edit()
                .putInt("last_surah", surah.number)
                .putInt("last_ayah", ayah)
                .apply();
    }

    @Override
    protected void onPause() {
        super.onPause();
        savePosition(currentAyah);
    }

    private class AyahAdapter extends BaseAdapter {
        @Override public int getCount() { return surah.ayahs.size(); }
        @Override public Object getItem(int pos) { return surah.ayahs.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            TextView t = convert instanceof TextView ? (TextView) convert : new TextView(ReaderActivity.this);
            t.setText(surah.ayahs.get(pos) + " ﴿" + Ui.arabicDigits(pos + 1) + "﴾");
            t.setTypeface(quranFont);
            t.setTextSize(fontSp);
            t.setTextColor(Ui.TEXT);
            t.setLineSpacing(0, 1.5f);
            t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            t.setTextDirection(View.TEXT_DIRECTION_RTL);
            t.setPadding(Ui.dp(ReaderActivity.this, 8), Ui.dp(ReaderActivity.this, 14),
                    Ui.dp(ReaderActivity.this, 8), Ui.dp(ReaderActivity.this, 14));
            t.setBackgroundColor(pos % 2 == 0 ? Ui.BG : Ui.CARD);
            return t;
        }
    }
}
