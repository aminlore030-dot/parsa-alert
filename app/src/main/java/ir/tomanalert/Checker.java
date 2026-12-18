package ir.tomanalert;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.NumberFormat;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fetches prices for the saved alerts and fires a notification for each one that is hit. */
final class Checker {
    static synchronized boolean run(Context c) {
        try {
            JSONArray alerts = new JSONArray(Store.get(c, "alerts", "[]"));
            Set<String> syms = new HashSet<>();
            for (int i = 0; i < alerts.length(); i++) {
                JSONObject a = alerts.getJSONObject(i);
                if (a.optBoolean("on", true) && !a.optBoolean("fired", false)) syms.add(a.getString("sym"));
            }
            if (syms.isEmpty()) return true;
            JSONObject p = fetch(android.text.TextUtils.join(",", syms));
            if (p == null) return false;
            boolean changed = false;
            for (int i = 0; i < alerts.length(); i++) {
                JSONObject a = alerts.getJSONObject(i);
                if (!a.optBoolean("on", true) || a.optBoolean("fired", false)) continue;
                String s = a.getString("sym");
                if (p.isNull(s)) continue;
                double now = p.getDouble(s), t = a.getDouble("price");
                boolean up = "up".equals(a.optString("dir", "up"));
                if (up ? now >= t : now <= t) {
                    a.put("fired", true); a.put("firedAt", System.currentTimeMillis()); a.put("firedPx", now);
                    changed = true;
                    String name = a.optString("name", s);
                    String unit = a.optString("unit", "");
                    String msg = name + (up ? " به بالای " : " به زیر ") + fmt(t) + " " + unit + " رسید. قیمت فعلی: " + fmt(now) + " " + unit;
                    if (a.optString("note", "").length() > 0) msg += "\n" + a.optString("note");
                    Notifier.show(c, (int) (a.optLong("id", i) % 100000), "🔔 هشدار " + name, msg);
                }
            }
            if (changed) Store.put(c, "alerts", alerts.toString());
            Store.put(c, "lastBg", String.valueOf(System.currentTimeMillis()));
            return true;
        } catch (Exception e) { return false; }
    }
    static String fmt(double v) {
        NumberFormat f = NumberFormat.getNumberInstance(new Locale("fa", "IR"));
        f.setMaximumFractionDigits(v >= 1000 ? 0 : v >= 10 ? 2 : 5);
        return f.format(v);
    }
    static JSONObject fetch(String syms) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(Store.API + "?s=" + syms).openConnection();
            h.setConnectTimeout(15000); h.setReadTimeout(15000);
            BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return new JSONObject(sb.toString()).getJSONObject("p");
        } catch (Exception e) { return null; } finally { if (h != null) h.disconnect(); }
    }
}
