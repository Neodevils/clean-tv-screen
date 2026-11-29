package tr.neodevils.temizekran;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Set;

public class HomeActivity extends Activity {
    // pkg, className (null = launcher), label
    private static final String[][] FAVORITES = {
        {"tr.neodevils.temizekran", "tr.neodevils.temizekran.UyduActivity", "Uydu TV"},
        {"org.xbmc.kodi", null, "İnternet TV"},
        {"tr.neodevils.temizekran", "tr.neodevils.temizekran.DiziActivity", "Kanal 7 Diziler"},
        {"org.smarttube.stable", null, "YouTube"},
        {"com.netflix.mediaclient", null, "Netflix"},
        {"com.ionitech.airscreen", null, "AirScreen"}
    };

    private static final Set<String> HIDDEN;
    private static final Set<String> NO_BANNER;
    private static final ComponentName TV_ICON;
    private static final long WEATHER_REFRESH_MS = 1800000;
    private static final long CLOCK_MS = 1000;

    private static final int BG = 0xFF10151D;
    private static final int CARD = 0xFF1B2331;
    private static final int CARD_STROKE = 0xFF2A3547;
    private static final int CARD_FOCUS = 0xFF26324C;
    private static final int ACCENT = 0xFF8AB4F8;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int TEXT_DIM = 0xFF9AA7B8;

    private LinearLayout appRow;
    private AnalogClock analogClock;
    private TextView clock;
    private TextView date;
    private float dp;
    private LinearLayout favRow;
    private LinearLayout weatherBox;
    private final Handler handler = new Handler();

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            analogClock.invalidate();
            updateClock();
            handler.postDelayed(this, CLOCK_MS);
        }
    };

    private final Runnable weatherTick = new Runnable() {
        @Override
        public void run() {
            loadWeather();
            handler.postDelayed(this, WEATHER_REFRESH_MS);
        }
    };

    private final BroadcastReceiver packagesChanged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadApps();
        }
    };

    static {
        NO_BANNER = new HashSet<String>();
        NO_BANNER.add("org.xbmc.kodi");
        NO_BANNER.add("tr.neodevils.temizekran");
        TV_ICON = new ComponentName("com.mstar.tv.tvplayer.ui",
                "com.mstar.tv.tvplayer.ui.RootActivity");
        HIDDEN = new HashSet<String>();
        HIDDEN.add("tr.neodevils.temizekran");
        HIDDEN.add("tr.neodevils.tvrapor");
        HIDDEN.add("com.ltvlauncher");
        HIDDEN.add("com.google.android.youtube");
        HIDDEN.add("com.android.vending");
        HIDDEN.add("com.google.android.gms");
        HIDDEN.add("com.mstar.android.setupwizard");
        HIDDEN.add("mstar.factorymenu.ui");
        HIDDEN.add("com.android.documentsui");
        HIDDEN.add("com.android.providers.downloads.ui");
        HIDDEN.add("com.android.htmlviewer");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        this.dp = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(px(40), px(20), px(40), px(10));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        column.addView(top);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        top.addView(left, new LinearLayout.LayoutParams(0, -2, 1.0f));

        AnalogClock clockView = new AnalogClock(this);
        this.analogClock = clockView;
        left.addView(clockView, new LinearLayout.LayoutParams(px(170), px(170)));

        this.date = label("", 20, TEXT_DIM);
        this.date.setPadding(0, px(10), 0, 0);
        left.addView(this.date);

        this.clock = label("", 16, ACCENT);
        this.clock.setPadding(0, px(2), 0, 0);
        left.addView(this.clock);

        LinearLayout weather = new LinearLayout(this);
        this.weatherBox = weather;
        weather.setOrientation(LinearLayout.VERTICAL);
        this.weatherBox.setBackground(card(CARD, CARD_STROKE, px(20)));
        this.weatherBox.setPadding(px(20), px(14), px(20), px(14));
        top.addView(this.weatherBox, new LinearLayout.LayoutParams(-2, -2));

        column.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1.0f));

        this.favRow = row(column, "Favoriler");
        this.appRow = row(column, "Uygulamalar");

        setContentView(root);
        GreetingService.start(this);
    }

    private LinearLayout row(LinearLayout parent, String title) {
        TextView header = new TextView(this);
        header.setText(title.toUpperCase(Locale.US));
        header.setTextColor(TEXT_DIM);
        header.setTextSize(13);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(px(4), px(10), 0, px(4));
        parent.addView(header);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setClipChildren(false);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setPadding(px(8), px(8), px(8), px(8));
        scroll.addView(row);
        parent.addView(scroll);
        return row;
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
        handler.post(this.clockTick);
        handler.post(this.weatherTick);
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(this.packagesChanged, filter);
        try {
            Mstar.ensureOffSource();
        } catch (Throwable th) {
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(this.clockTick);
        handler.removeCallbacks(this.weatherTick);
        try {
            unregisterReceiver(this.packagesChanged);
        } catch (Throwable th) {
        }
    }

    private void loadWeather() {
        Weather cached = Weather.load(this, false);
        if (cached != null) {
            showWeather(cached);
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Weather fresh = Weather.load(HomeActivity.this, true);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (fresh != null) {
                            showWeather(fresh);
                        }
                    }
                });
            }
        }).start();
    }

    private void showWeather(Weather weather) {
        this.weatherBox.removeAllViews();
        Weather.Hour now = weather.now();
        if (now == null) {
            return;
        }
        TextView current = label(
                Weather.symbol(now.code, isNight(now.hour())) + "  "
                        + Math.round(now.temp) + "°  " + Weather.label(now.code)
                        + "  ·  " + Weather.PLACE,
                20, TEXT);
        this.weatherBox.addView(current);

        Weather.Hour rain = weather.rainLaterToday();
        if (rain != null) {
            TextView warn = label("☂  Saat " + rain.time.substring(11, 16)
                    + " civarı yağmur bekleniyor (%" + rain.rainProb
                    + ") — çamaşırları içeri alın", 14, 0xFFFFB4AB);
            warn.setPadding(0, px(6), 0, 0);
            this.weatherBox.addView(warn);
        }

        this.weatherBox.addView(dayRow(weather, Weather.today(), "Bugün", now));
        this.weatherBox.addView(dayRow(weather, Weather.tomorrow(), "Yarın", null));
    }

    private View dayRow(Weather weather, String day, String labelText, Weather.Hour current) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(16);
        row.setPadding(0, px(8), 0, 0);
        TextView name = label(labelText, 13, TEXT_DIM);
        row.addView(name, new LinearLayout.LayoutParams(px(48), -2));

        int nowSlot = current == null ? -1 : current.hour() / 3;
        for (Weather.Hour hour : weather.hours) {
            if (hour.day().equals(day) && hour.hour() % 3 == 0) {
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(17);
                cell.setPadding(px(3), px(4), px(3), px(4));
                if (hour.hour() / 3 == nowSlot) {
                    cell.setBackground(card(0x338AB4F8, 0, px(10)));
                } else if (hour.day().equals(Weather.today()) && current != null
                        && hour.hour() < current.hour() - 2) {
                    cell.setAlpha(0.45f);
                }
                cell.addView(label(String.format(Locale.US, "%02d", hour.hour()), 11, TEXT_DIM));
                cell.addView(label(Weather.symbol(hour.code, isNight(hour.hour())), 17, TEXT));
                cell.addView(label(Math.round(hour.temp) + "°", 13, TEXT));
                cell.addView(label(hour.rainProb >= 20 ? "%" + hour.rainProb : " ", 10,
                        hour.rainProb >= 50 ? 0xFFFF8A80 : 0xFF8A93A3));
                row.addView(cell, new LinearLayout.LayoutParams(px(46), -2));
            }
        }
        return row;
    }

    private static boolean isNight(int hour) {
        return hour < 7 || hour >= 19;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void updateClock() {
        Date now = new Date();
        Locale tr = new Locale("tr", "TR");
        this.date.setText(new SimpleDateFormat("d MMMM EEEE", tr).format(now));
        this.clock.setText(new SimpleDateFormat("HH:mm", tr).format(now));
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        LinkedHashMap<String, ResolveInfo> launchable = new LinkedHashMap<String, ResolveInfo>();
        String[] categories = {
            "android.intent.category.LEANBACK_LAUNCHER",
            "android.intent.category.LAUNCHER"
        };
        for (String category : categories) {
            for (ResolveInfo info : pm.queryIntentActivities(
                    new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                String pkg = info.activityInfo.packageName;
                if (!launchable.containsKey(pkg)) {
                    launchable.put(pkg, info);
                }
            }
        }

        this.favRow.removeAllViews();
        Set<String> shown = new HashSet<String>();
        View first = null;
        for (String[] fav : FAVORITES) {
            ComponentName component;
            if (fav[1] != null) {
                component = new ComponentName(fav[0], fav[1]);
                try {
                    pm.getActivityInfo(component, 0);
                } catch (Throwable th) {
                    component = null;
                }
            } else if (!launchable.containsKey(fav[0])) {
                component = null;
            } else {
                ActivityInfo ai = launchable.get(fav[0]).activityInfo;
                component = new ComponentName(ai.packageName, ai.name);
            }
            if (component != null) {
                View big = bigCard(component, fav[2]);
                this.favRow.addView(big);
                if (first == null) {
                    first = big;
                }
                shown.add(fav[0]);
            }
        }

        ArrayList<ResolveInfo> rest = new ArrayList<ResolveInfo>();
        for (ResolveInfo info : launchable.values()) {
            String pkg = info.activityInfo.packageName;
            if (!shown.contains(pkg) && !HIDDEN.contains(pkg)) {
                rest.add(info);
            }
        }
        Collections.sort(rest, new Comparator<ResolveInfo>() {
            @Override
            public int compare(ResolveInfo a, ResolveInfo b) {
                return String.valueOf(a.loadLabel(pm)).compareToIgnoreCase(
                        String.valueOf(b.loadLabel(pm)));
            }
        });

        this.appRow.removeAllViews();
        for (ResolveInfo info : rest) {
            this.appRow.addView(smallCard(
                    new ComponentName(info.activityInfo.packageName, info.activityInfo.name),
                    String.valueOf(info.loadLabel(pm))));
        }
        if (!launchable.containsKey("com.android.tv.settings")) {
            this.appRow.addView(smallCard(new ComponentName(
                    "com.android.tv.settings", "com.android.tv.settings.MainSettings"),
                    "Ayarlar"));
        }
        if (first != null) {
            final View target = first;
            favRow.post(new Runnable() {
                @Override
                public void run() {
                    if (getCurrentFocus() == null) {
                        target.requestFocus();
                    }
                }
            });
        }
    }

    private View bigCard(ComponentName component, String title) {
        PackageManager pm = getPackageManager();
        Drawable banner = null;
        if (!NO_BANNER.contains(component.getPackageName())) {
            try {
                banner = pm.getActivityBanner(component);
            } catch (Throwable th) {
            }
            if (banner == null) {
                try {
                    banner = pm.getApplicationBanner(component.getPackageName());
                } catch (Throwable th) {
                }
            }
        }
        Drawable icon;
        try {
            icon = pm.getActivityIcon(component.getClassName().endsWith(".UyduActivity")
                    ? TV_ICON : component);
        } catch (Throwable th) {
            icon = null;
        }

        FrameLayout card = glassCard(px(200), px(110), px(10));
        if (banner != null) {
            ImageView image = new ImageView(this);
            image.setImageDrawable(banner);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setClipToOutline(true);
            image.setBackground(card(0, CARD_STROKE, px(14)));
            FrameLayout.LayoutParams imgLp = new FrameLayout.LayoutParams(-1, -1);
            imgLp.setMargins(px(3), px(3), px(3), px(3));
            card.addView(image, imgLp);
        } else {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(17);
            if (component.getClassName().endsWith(".DiziActivity")) {
                TextView badge = label("7", 30, TEXT);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setBackground(card(0xFFB71C1C, 0, px(12)));
                box.addView(badge, new LinearLayout.LayoutParams(px(52), px(52)));
            } else {
                ImageView image = new ImageView(this);
                image.setImageDrawable(icon);
                box.addView(image, new LinearLayout.LayoutParams(px(52), px(52)));
            }
            TextView name = label(title, 17, TEXT);
            name.setPadding(0, px(8), 0, 0);
            box.addView(name);
            card.addView(box, new FrameLayout.LayoutParams(-1, -1));
        }
        wire(card, component);
        return card;
    }

    private View smallCard(ComponentName component, String title) {
        Drawable icon;
        try {
            icon = getPackageManager().getActivityIcon(component);
        } catch (Throwable th) {
            icon = null;
        }
        FrameLayout card = glassCard(px(120), px(80), px(10));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(17);
        ImageView image = new ImageView(this);
        image.setImageDrawable(icon);
        box.addView(image, new LinearLayout.LayoutParams(px(38), px(38)));
        TextView name = label(title, 13, TEXT);
        name.setPadding(px(6), px(8), px(6), 0);
        name.setSingleLine(true);
        name.setMaxLines(1);
        box.addView(name);
        card.addView(box, new FrameLayout.LayoutParams(-1, -1));
        wire(card, component);
        return card;
    }

    private TextView label(String text, int sizeSp, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(sizeSp);
        view.setSingleLine(true);
        view.setGravity(17);
        return view;
    }

    private FrameLayout glassCard(int width, int height, int margin) {
        FrameLayout card = new FrameLayout(this);
        card.setBackground(card(CARD, CARD_STROKE, px(18)));
        card.setFocusable(true);
        card.setClickable(true);
        card.setElevation(px(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height);
        lp.setMargins(margin, px(5), margin, px(5));
        card.setLayoutParams(lp);
        return card;
    }

    private GradientDrawable card(int fill, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radius);
        if (stroke != 0) {
            drawable.setStroke(Math.max(1, px(1)), stroke);
        }
        return drawable;
    }

    private void wire(View view, final ComponentName component) {
        view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                v.animate().scaleX(hasFocus ? 1.06f : 1.0f)
                        .scaleY(hasFocus ? 1.06f : 1.0f)
                        .translationZ(hasFocus ? px(12) : 0)
                        .setDuration(150).start();
                GradientDrawable bg = card(hasFocus ? CARD_FOCUS : CARD,
                        hasFocus ? ACCENT : CARD_STROKE, px(18));
                if (hasFocus) {
                    bg.setStroke(Math.max(1, px(2)), ACCENT);
                }
                v.setBackground(bg);
                if (v instanceof FrameLayout) {
                    if (hasFocus) {
                        GradientDrawable ring = new GradientDrawable();
                        ring.setColor(0x00000000);
                        ring.setStroke(px(3), ACCENT);
                        ring.setCornerRadius(px(18));
                        ((FrameLayout) v).setForeground(ring);
                    } else {
                        ((FrameLayout) v).setForeground(null);
                    }
                }
                ViewGroup parent = (ViewGroup) v.getParent();
                if (hasFocus && parent != null && parent.getParent() instanceof HorizontalScrollView) {
                    HorizontalScrollView scroll = (HorizontalScrollView) parent.getParent();
                    scroll.smoothScrollTo(
                            Math.max(0, v.getLeft() - (scroll.getWidth() - v.getWidth()) / 2), 0);
                }
            }
        });
        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent intent = new Intent(Intent.ACTION_MAIN);
                    intent.setComponent(component);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                } catch (Throwable th) {
                    Toast.makeText(HomeActivity.this, "Açılamadı", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private int px(float value) {
        return Math.round(value * this.dp);
    }

    private static class AnalogClock extends View {
        private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hourPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint minPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint secPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint numPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Calendar cal = Calendar.getInstance();
        private final float density;

        AnalogClock(Context context) {
            super(context);
            this.density = context.getResources().getDisplayMetrics().density;
            this.facePaint.setColor(CARD);
            this.facePaint.setStyle(Paint.Style.FILL);
            this.ringPaint.setColor(CARD_STROKE);
            this.ringPaint.setStyle(Paint.Style.STROKE);
            this.ringPaint.setStrokeWidth(dp(2));
            this.tickPaint.setColor(TEXT_DIM);
            this.tickPaint.setStyle(Paint.Style.STROKE);
            this.tickPaint.setStrokeCap(Paint.Cap.ROUND);
            this.hourPaint.setColor(TEXT);
            this.hourPaint.setStyle(Paint.Style.STROKE);
            this.hourPaint.setStrokeCap(Paint.Cap.ROUND);
            this.minPaint.setColor(TEXT);
            this.minPaint.setStyle(Paint.Style.STROKE);
            this.minPaint.setStrokeCap(Paint.Cap.ROUND);
            this.secPaint.setColor(ACCENT);
            this.secPaint.setStyle(Paint.Style.STROKE);
            this.secPaint.setStrokeCap(Paint.Cap.ROUND);
            this.numPaint.setColor(TEXT);
            this.numPaint.setTypeface(Typeface.DEFAULT_BOLD);
            this.numPaint.setTextAlign(Paint.Align.CENTER);
            this.dotPaint.setColor(ACCENT);
            this.dotPaint.setStyle(Paint.Style.FILL);
        }

        private float dp(float value) {
            return value * this.density;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float r = Math.min(w, h) / 2f * 0.94f;

            canvas.drawCircle(cx, cy, r, this.facePaint);
            canvas.drawCircle(cx, cy, r, this.ringPaint);

            for (int i = 0; i < 60; i++) {
                double angle = Math.toRadians(i * 6f - 90f);
                boolean major = i % 5 == 0;
                float inner = r * (major ? 0.80f : 0.86f);
                float outer = r * 0.92f;
                this.tickPaint.setStrokeWidth(dp(major ? 3 : 1.5f));
                this.tickPaint.setColor(major ? TEXT : TEXT_DIM);
                canvas.drawLine(
                        cx + (float) (inner * Math.cos(angle)),
                        cy + (float) (inner * Math.sin(angle)),
                        cx + (float) (outer * Math.cos(angle)),
                        cy + (float) (outer * Math.sin(angle)),
                        this.tickPaint);
            }

            this.numPaint.setTextSize(r * 0.17f);
            float numRadius = r * 0.64f;
            float numOffset = r * 0.06f;
            for (int n = 1; n <= 12; n++) {
                double angle = Math.toRadians(n * 30f - 90f);
                canvas.drawText(String.valueOf(n),
                        cx + (float) (numRadius * Math.cos(angle)),
                        cy + (float) (numRadius * Math.sin(angle)) + numOffset,
                        this.numPaint);
            }

            this.cal.setTimeInMillis(System.currentTimeMillis());
            int hour = this.cal.get(Calendar.HOUR);
            int minute = this.cal.get(Calendar.MINUTE);
            int second = this.cal.get(Calendar.SECOND);
            int milli = this.cal.get(Calendar.MILLISECOND);

            float hourAngle = (float) Math.toRadians(
                    (hour % 12 + minute / 60f) * 30f - 90f);
            float minAngle = (float) Math.toRadians(
                    (minute + second / 60f) * 6f - 90f);
            float secAngle = (float) Math.toRadians(
                    (second + milli / 1000f) * 6f - 90f);

            hand(canvas, cx, cy, r * 0.5f, hourAngle, dp(6), this.hourPaint);
            hand(canvas, cx, cy, r * 0.72f, minAngle, dp(4), this.minPaint);
            hand(canvas, cx, cy, r * 0.82f, secAngle, dp(2), this.secPaint);

            canvas.drawCircle(cx, cy, dp(5), this.dotPaint);
            canvas.drawCircle(cx, cy, dp(2), this.facePaint);
        }

        private void hand(Canvas canvas, float cx, float cy, float len,
                float angle, float width, Paint paint) {
            paint.setStrokeWidth(width);
            canvas.drawLine(cx, cy,
                    cx + (float) (len * Math.cos(angle)),
                    cy + (float) (len * Math.sin(angle)), paint);
        }
    }
}
