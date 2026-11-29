package tr.neodevils.temizekran;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.IBinder;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class GreetingService extends Service {
    static final String ACTION_SPEAK = "tr.neodevils.temizekran.SPEAK";
    private static final String[] DAYS = {
        "pazar", "pazartesi", "sali", "carsamba", "persembe", "cuma", "cumartesi"
    };
    private static final long MIN_GAP_MS = 120000;

    private long lastSpoken;
    private MediaPlayer player;
    private final Handler handler = new Handler();

    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    greet(false);
                }
            }, 6000);
        }
    };

    static void start(Context context) {
        context.startService(new Intent(context, GreetingService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        registerReceiver(screenOn, new IntentFilter(Intent.ACTION_SCREEN_ON));
        startForeground(1, new Notification.Builder(this)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Temiz Ekran")
                .setPriority(Notification.PRIORITY_MIN)
                .build());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            if (ACTION_SPEAK.equals(intent.getAction())) {
                greet(true);
            } else if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        greet(false);
                    }
                }, 15000);
            }
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(screenOn);
        } catch (Throwable th) {
        }
        release();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void greet(boolean force) {
        long now = System.currentTimeMillis();
        if (force || now - lastSpoken >= MIN_GAP_MS) {
            lastSpoken = now;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Weather weather = Weather.load(GreetingService.this, true);
                    List<String> clips = new ArrayList<String>();
                    String day = DAYS[Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1];
                    if (weather == null || weather.tonight().isEmpty()) {
                        clips.add(day + "_yok");
                    } else {
                        clips.add(day + "_" + Weather.tonightCategory(weather.tonight()));
                        if (weather.rainLaterToday() != null) {
                            clips.add("camasir");
                        }
                    }
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            play(clips, 0);
                        }
                    });
                }
            }).start();
        }
    }

    private void play(final List<String> clips, final int index) {
        release();
        if (index >= clips.size()) {
            return;
        }
        try {
            AssetFileDescriptor afd = getAssets().openFd("ses/" + clips.get(index) + ".m4a");
            MediaPlayer mp = new MediaPlayer();
            player = mp;
            mp.setAudioStreamType(3);
            player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mediaPlayer) {
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            play(clips, index + 1);
                        }
                    }, 400);
                }
            });
            player.prepare();
            player.start();
        } catch (Throwable th) {
            play(clips, index + 1);
        }
    }

    private void release() {
        if (player != null) {
            try {
                player.release();
            } catch (Throwable th) {
            }
            player = null;
        }
    }
}
