package tr.neodevils.temizekran;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class UyduActivity extends Activity {
    private static final String TAG = "UyduTV";
    private static final long DIGIT_MS = 1800;
    private static final long INFO_MS = 4000;

    private ChannelAdapter adapter;
    private final Runnable applyDigits;
    private Mstar.Program current;
    private TextView digits;
    private float dp;
    private final Handler handler = new Handler();
    private final Runnable hideInfo;
    private LinearLayout info;
    private TextView infoClock;
    private TextView infoName;
    private TextView infoNumber;
    private ListView list;
    private TextView message;
    private LinearLayout panel;
    private SharedPreferences prefs;
    private final List<Mstar.Program> radio = new ArrayList<Mstar.Program>();
    private TextView radioCard;
    private List<Mstar.Program> shown;
    private TextView tabRadio;
    private TextView tabTv;
    private final List<Mstar.Program> tv = new ArrayList<Mstar.Program>();
    private final StringBuilder typed = new StringBuilder();

    public UyduActivity() {
        this.shown = this.tv;
        this.hideInfo = new Runnable() {
            @Override
            public void run() {
                info.setVisibility(View.GONE);
            }
        };
        this.applyDigits = new Runnable() {
            @Override
            public void run() {
                int num;
                try {
                    num = Integer.parseInt(typed.toString());
                } catch (Throwable th) {
                    num = 0;
                }
                typed.setLength(0);
                digits.setVisibility(View.GONE);
                List<Mstar.Program> list = (current == null || current.type != Mstar.TYPE_RADIO)
                        ? tv : radio;
                if (num >= 1 && num <= list.size()) {
                    tune(list.get(num - 1));
                }
            }
        };
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        this.dp = getResources().getDisplayMetrics().density;
        this.prefs = getSharedPreferences("uydu", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0);

        TextView radioCard = text("", 34, Color.WHITE);
        this.radioCard = radioCard;
        radioCard.setGravity(17);
        this.radioCard.setBackgroundColor(0xFF101418);
        this.radioCard.setVisibility(View.GONE);
        root.addView(this.radioCard, new FrameLayout.LayoutParams(-1, -1));

        TextView message = text("Kanallar yükleniyor…", 22, Color.WHITE);
        this.message = message;
        message.setBackground(glass(0xCC000000));
        this.message.setPadding(px(24), px(14), px(24), px(14));
        root.addView(this.message, new FrameLayout.LayoutParams(-2, -2, 17));

        buildInfo(root);
        buildPanel(root);

        TextView digits = text("", 40, Color.WHITE);
        this.digits = digits;
        this.digits.setBackground(glass(0xB3000000));
        this.digits.setPadding(px(20), px(8), px(20), px(8));
        this.digits.setVisibility(View.GONE);
        FrameLayout.LayoutParams digitsLp = new FrameLayout.LayoutParams(-2, -2, 8388661);
        digitsLp.setMargins(0, px(32), px(40), 0);
        root.addView(this.digits, digitsLp);

        setContentView(root);
        load();
    }

    private void buildInfo(FrameLayout root) {
        LinearLayout info = new LinearLayout(this);
        this.info = info;
        info.setOrientation(LinearLayout.HORIZONTAL);
        this.info.setGravity(16);
        this.info.setBackground(glass(0xB3000000));
        this.info.setPadding(px(24), px(14), px(24), px(14));
        TextView number = text("", 34, Color.WHITE);
        this.infoNumber = number;
        number.setTypeface(Typeface.create("sans-serif-light", 0));
        this.info.addView(this.infoNumber);
        TextView name = text("", 26, Color.WHITE);
        this.infoName = name;
        name.setPadding(px(18), 0, px(18), 0);
        this.info.addView(this.infoName, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView clock = text("", 22, 0xFF9AA4B2);
        this.infoClock = clock;
        this.info.addView(this.infoClock);
        this.info.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, 80);
        lp.setMargins(px(48), 0, px(48), px(32));
        root.addView(this.info, lp);
    }

    private void buildPanel(FrameLayout root) {
        LinearLayout panel = new LinearLayout(this);
        this.panel = panel;
        panel.setOrientation(LinearLayout.VERTICAL);
        this.panel.setBackground(glass(0xF20A0C10));
        this.panel.setPadding(px(12), px(14), px(12), px(14));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(1);
        this.tabTv = text("Televizyon", 18, Color.WHITE);
        this.tabRadio = text("Radyo", 18, 0xFF9AA4B2);
        this.tabTv.setPadding(px(16), px(6), px(16), px(6));
        this.tabRadio.setPadding(px(16), px(6), px(16), px(6));
        tabs.addView(this.tabTv);
        tabs.addView(this.tabRadio);
        this.panel.addView(tabs);

        TextView hint = text("◀ ▶ liste değiştir   ·   OK izle", 12, 0xFF7C8798);
        hint.setGravity(17);
        hint.setPadding(0, px(4), 0, px(8));
        this.panel.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        ListView list = new ListView(this);
        this.list = list;
        list.setDivider(null);
        this.list.setSelector(glass(0x40FFFFFF));
        this.list.setDrawSelectorOnTop(false);
        this.list.setVerticalScrollBarEnabled(false);
        ChannelAdapter adapter = new ChannelAdapter();
        this.adapter = adapter;
        this.list.setAdapter(adapter);
        this.list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                tune(shown.get(position));
                hidePanel();
            }
        });
        this.panel.addView(this.list, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        this.panel.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(300), -1, 8388611);
        lp.setMargins(px(32), px(28), 0, px(28));
        root.addView(this.panel, lp);
    }

    private void showPanel(List<Mstar.Program> list) {
        this.shown = list;
        this.tabTv.setBackground(list == this.tv ? glass(0x40FFFFFF) : null);
        this.tabRadio.setBackground(list == this.radio ? glass(0x40FFFFFF) : null);
        this.tabTv.setTextColor(list == this.tv ? Color.WHITE : 0xFF9AA4B2);
        this.tabRadio.setTextColor(list == this.radio ? Color.WHITE : 0xFF9AA4B2);
        this.adapter.notifyDataSetChanged();
        this.panel.setVisibility(View.VISIBLE);
        Mstar.Program cur = this.current;
        int sel = cur != null ? Math.max(0, list.indexOf(cur)) : 0;
        this.list.requestFocus();
        this.list.setSelectionFromTop(sel, px(160));
        this.info.setVisibility(View.GONE);
    }

    private void hidePanel() {
        this.panel.setVisibility(View.GONE);
    }

    private class ChannelAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row = (LinearLayout) convertView;
            if (row == null) {
                row = new LinearLayout(UyduActivity.this);
                row.setPadding(px(12), px(9), px(12), px(9));
                row.addView(text("", 16, 0xFF9AA4B2), new LinearLayout.LayoutParams(px(44), -2));
                row.addView(text("", 17, Color.WHITE));
            }
            Mstar.Program program = shown.get(position);
            ((TextView) row.getChildAt(0)).setText(String.valueOf(position + 1));
            TextView name = (TextView) row.getChildAt(1);
            name.setText(program.name);
            name.setTypeface(null, program == current ? Typeface.BOLD : Typeface.NORMAL);
            return row;
        }
    }

    private void load() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String error = null;
                List<Mstar.Program> found = new ArrayList<Mstar.Program>();
                if (!Mstar.available()) {
                    error = "Uydu alıcısına erişilemedi";
                } else {
                    try {
                        Mstar.ensureDtvSource();
                        found.addAll(Mstar.programs());
                    } catch (Throwable th) {
                        Log.e(TAG, "kanal listesi", th);
                        error = "Kanal listesi okunamadı";
                    }
                }
                final String err = error;
                final List<Mstar.Program> result = found;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        loaded(result, err);
                    }
                });
            }
        }).start();
    }

    private void loaded(List<Mstar.Program> list, String error) {
        if (error != null) {
            this.message.setText(error);
            return;
        }
        this.tv.clear();
        this.radio.clear();
        for (Mstar.Program program : list) {
            (program.type == Mstar.TYPE_RADIO ? this.radio : this.tv).add(program);
        }
        this.message.setVisibility(View.GONE);
        if (this.tv.isEmpty() && this.radio.isEmpty()) {
            this.message.setText("Kayıtlı kanal yok");
            this.message.setVisibility(View.VISIBLE);
            return;
        }
        int savedNum = this.prefs.getInt("num", -1);
        int savedType = this.prefs.getInt("type", Mstar.TYPE_TV);
        Mstar.Program pick = null;
        List<Mstar.Program> pool = savedType == Mstar.TYPE_RADIO ? this.radio : this.tv;
        for (Mstar.Program program : pool) {
            if (program.number == savedNum) {
                pick = program;
            }
        }
        if (pick == null) {
            pick = (this.tv.isEmpty() ? this.radio : this.tv).get(0);
        }
        tune(pick);
    }

    private void tune(Mstar.Program program) {
        boolean ok;
        this.current = program;
        this.prefs.edit().putInt("num", program.number).putInt("type", program.type).apply();
        try {
            ok = Mstar.select(program.number, program.type);
        } catch (Throwable th) {
            Log.e(TAG, "selectProgram", th);
            ok = false;
        }
        Log.i(TAG, "kanal " + program.number + "/" + program.type + " " + program.name + " -> " + ok);
        boolean isRadio = program.type == Mstar.TYPE_RADIO;
        this.radioCard.setText(isRadio ? "♪\n" + program.name : "");
        this.radioCard.setVisibility(isRadio ? View.VISIBLE : View.GONE);
        showInfo();
        this.adapter.notifyDataSetChanged();
    }

    private void step(int delta) {
        Mstar.Program cur = this.current;
        List<Mstar.Program> list = (cur == null || cur.type != Mstar.TYPE_RADIO) ? this.tv : this.radio;
        if (list.isEmpty()) {
            return;
        }
        int idx = Math.max(0, list.indexOf(this.current));
        tune(list.get(((idx + delta) % list.size() + list.size()) % list.size()));
    }

    private void showInfo() {
        Mstar.Program program = this.current;
        if (program == null) {
            return;
        }
        List<Mstar.Program> pool = program.type == Mstar.TYPE_RADIO ? this.radio : this.tv;
        this.infoNumber.setText(String.valueOf(pool.indexOf(this.current) + 1));
        this.infoName.setText(this.current.name
                + (this.current.type == Mstar.TYPE_RADIO ? "  ·  Radyo" : ""));
        this.infoClock.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()));
        this.info.setVisibility(View.VISIBLE);
        this.handler.removeCallbacks(this.hideInfo);
        this.handler.postDelayed(this.hideInfo, INFO_MS);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (Mstar.available()) {
            try {
                Mstar.ensureDtvSource();
            } catch (Throwable th) {
            }
            Mstar.Program program = this.current;
            if (program != null) {
                tune(program);
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean panelOpen = this.panel.getVisibility() == View.VISIBLE;
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            if (this.typed.length() < 3) {
                this.typed.append(keyCode - KeyEvent.KEYCODE_0);
            }
            this.digits.setText(this.typed.toString());
            this.digits.setVisibility(View.VISIBLE);
            this.handler.removeCallbacks(this.applyDigits);
            this.handler.postDelayed(this.applyDigits, DIGIT_MS);
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_BACK:
                if (panelOpen) {
                    hidePanel();
                    return true;
                }
                finish();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (!panelOpen) {
                    step(1);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (!panelOpen) {
                    step(-1);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (panelOpen) {
                    List<Mstar.Program> other = this.shown == this.tv ? this.radio : this.tv;
                    showPanel(other);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (!panelOpen) {
                    Mstar.Program cur = this.current;
                    showPanel(cur == null || cur.type != Mstar.TYPE_RADIO ? this.tv : this.radio);
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_INFO:
                showInfo();
                return true;
            case KeyEvent.KEYCODE_CHANNEL_UP:
                step(1);
                return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
                step(-1);
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private TextView text(String value, int sizeSp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        return view;
    }

    private GradientDrawable glass(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(px(16));
        drawable.setStroke(Math.max(1, px(1)), 0x33FFFFFF);
        return drawable;
    }

    private int px(float value) {
        return Math.round(value * this.dp);
    }
}
