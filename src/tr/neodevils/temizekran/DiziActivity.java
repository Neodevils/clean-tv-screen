package tr.neodevils.temizekran;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class DiziActivity extends Activity {
    private static final String[][] KANALLAR = {
        {"Gelin", "Tam bölümler · sürekli yayın", "UC0vRwRiJdcIKoa2bbQZzo2Q"},
        {"Kalbim Sana Emanet", "Resmi dizi kanalı", "UCkhcJ6Pzzhxf-UNpGy_RYmw"},
        {"Gir Dünyama", "Resmi dizi kanalı", "UCU2_uN1YQ2suiGjFiCyfYjQ"},
        {"Kanal 7 Dizileri", "Tüm diziler", "UCUZ-3tW6yl6uTxgLhuFLgsQ"},
        {"Kanal 7", "Ana kanal", "UC0eqqV7viCLfcT39SphmHBQ"}
    };

    private float dp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        this.dp = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF101418);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(1);
        root.addView(column, new FrameLayout.LayoutParams(px(420), -2, 17));

        TextView title = text("Kanal 7 Diziler", 30, Color.WHITE);
        title.setPadding(0, 0, 0, px(6));
        column.addView(title);
        TextView subtitle = text("YouTube'daki resmi kanallar", 14, 0xFF9AA4B2);
        subtitle.setPadding(0, 0, 0, px(18));
        column.addView(subtitle);

        View first = null;
        for (final String[] kanal : KANALLAR) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(px(20), px(12), px(20), px(12));
            row.setFocusable(true);
            row.setClickable(true);
            row.setBackground(glass(false));
            row.addView(text(kanal[0], 20, Color.WHITE));
            row.addView(text(kanal[1], 13, 0xFF9AA4B2));
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View view, boolean hasFocus) {
                    view.setBackground(glass(hasFocus));
                    view.animate().scaleX(hasFocus ? 1.04f : 1.0f)
                            .scaleY(hasFocus ? 1.04f : 1.0f).setDuration(120).start();
                }
            });
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    open(kanal[2]);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, px(6), 0, px(6));
            column.addView(row, lp);
            if (first == null) {
                first = row;
            }
        }

        setContentView(root);
        if (first != null) {
            first.requestFocus();
        }
    }

    private void open(String channelId) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/channel/" + channelId));
            intent.setPackage("org.smarttube.stable");
            startActivity(intent);
        } catch (Throwable th) {
            Toast.makeText(this, "YouTube (SmartTube) açılamadı", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView text(String value, int sizeSp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        return view;
    }

    private GradientDrawable glass(boolean focused) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(focused ? 0xFF2C3648 : 0xFF1C222C);
        drawable.setCornerRadius(px(16));
        drawable.setStroke(Math.max(1, px(1)), focused ? 0xFF8AB4F8 : 0xFF2A3140);
        return drawable;
    }

    private int px(float value) {
        return Math.round(value * this.dp);
    }
}
