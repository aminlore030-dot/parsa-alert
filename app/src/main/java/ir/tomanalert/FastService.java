package ir.tomanalert;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import org.json.JSONObject;

/** "Fast mode": checks prices every minute while the user keeps it on (persistent notification). */
public class FastService extends Service {
    static final String CH = "fast";
    static final int NID = 7001;
    private HandlerThread th;
    private Handler h;

    static boolean enabled(Context c) { return "1".equals(Store.get(c, "u_fast", "0")); }

    static void apply(Context c) {
        Intent i = new Intent(c, FastService.class);
        if (enabled(c)) {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } else c.stopService(i);
    }

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "حالت سریع", NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
        Notification n = build("حالت سریع روشن است — چک قیمت هر دقیقه");
        if (Build.VERSION.SDK_INT >= 34) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NID, n);
        th = new HandlerThread("fast"); th.start();
        h = new Handler(th.getLooper());
        h.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!enabled(FastService.this)) { stopSelf(); return; }
            Checker.run(FastService.this);
            try {
                JSONObject p = new JSONObject(Store.get(FastService.this, "px", "{}"));
                boolean rial = "r".equals(Store.get(FastService.this, "unit", "t"));
                String t = "تتر " + (p.isNull("USDTIRT") ? "—" : Checker.fmt(p.getDouble("USDTIRT") * (rial ? 10 : 1)))
                        + " · طلا۱۸ " + (p.isNull("GERAM18") ? "—" : Checker.fmt(p.getDouble("GERAM18") * (rial ? 10 : 1)));
                getSystemService(NotificationManager.class).notify(NID, build(t));
            } catch (Exception e) { /* ignore */ }
            h.postDelayed(this, 60000);
        }
    };

    private Notification build(String text) {
        PendingIntent pi = PendingIntent.getActivity(this, 3, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new NotificationCompat.Builder(this, CH).setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Parsa Alert · حالت سریع").setContentText(text).setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_MIN).setOnlyAlertOnce(true).setContentIntent(pi).build();
    }

    @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
    @Override public void onDestroy() { if (h != null) h.removeCallbacksAndMessages(null); if (th != null) th.quitSafely(); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
