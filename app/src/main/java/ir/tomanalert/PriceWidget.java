package ir.tomanalert;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONObject;

public class PriceWidget extends AppWidgetProvider {
    static final String REFRESH = "ir.tomanalert.REFRESH";
    static final String[] SYMS = {"USDTIRT", "GERAM18", "EMAMI"};
    static final int[] P = {R.id.w_p1, R.id.w_p2, R.id.w_p3}, C = {R.id.w_c1, R.id.w_c2, R.id.w_c3};

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { draw(c); refreshAsync(c); }

    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (REFRESH.equals(i.getAction())) refreshAsync(c);
    }

    static void refreshAsync(Context c) {
        final Context a = c.getApplicationContext();
        new Thread(() -> { Checker.fetchAll(a); draw(a); }).start();
    }

    static void draw(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PriceWidget.class));
        if (ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        boolean rial = "r".equals(Store.get(c, "unit", "t"));
        try {
            JSONObject p = new JSONObject(Store.get(c, "px", "{}"));
            JSONObject ch = new JSONObject(Store.get(c, "chg", "{}"));
            for (int k = 0; k < SYMS.length; k++) {
                String s = SYMS[k];
                v.setTextViewText(P[k], p.isNull(s) ? "—" : Checker.fmt(p.getDouble(s) * (rial ? 10 : 1)));
                if (!ch.isNull(s)) {
                    double d = ch.getDouble(s);
                    v.setTextViewText(C[k], (d > 0 ? "▲" : d < 0 ? "▼" : "") + Checker.fmt(Math.abs(d)) + "٪");
                    v.setTextColor(C[k], d > 0 ? 0xFF4ADE80 : d < 0 ? 0xFFF87171 : 0xFF8E97C0);
                } else v.setTextViewText(C[k], "");
            }
        } catch (Exception e) { /* keep last */ }
        long t = 0; try { t = Long.parseLong(Store.get(c, "pxAt", "0")); } catch (Exception e) {}
        v.setTextViewText(R.id.w_time, t > 0 ? new SimpleDateFormat("HH:mm", new Locale("fa", "IR")).format(new Date(t)) : "");
        v.setTextViewText(R.id.w_unit, rial ? "قیمت‌ها به ریال" : "قیمت‌ها به تومان");
        Intent open = new Intent(c, MainActivity.class);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        Intent rf = new Intent(c, PriceWidget.class).setAction(REFRESH);
        v.setOnClickPendingIntent(R.id.w_time, PendingIntent.getBroadcast(c, 2, rf, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        m.updateAppWidget(ids, v);
    }
}
