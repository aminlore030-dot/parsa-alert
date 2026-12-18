package ir.tomanalert;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.NumberFormat;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Background check: fetches prices (alerts + widget), fires notifications.
 * Alert types: "price" (dir up/dn, price) and "pct" (dir up/dn/both, pct, base). repeat: re-arms itself.
 */
final class Checker {
    static synchronized boolean run(Context c) {
        try {
            JSONArray alerts = new JSONArray(Store.get(c, "alerts", "[]"));
            Set<String> syms = new LinkedHashSet<>();
            for (String s : PriceWidget.SYMS) syms.add(s);
            for (int i = 0; i < alerts.length(); i++) {
                JSONObject a = alerts.getJSONObject(i);
                if (!a.optBoolean("fired", false) || a.optBoolean("repeat", false)) syms.add(a.getString("sym"));
            }
            JSONObject res = fetch(android.text.TextUtils.join(",", syms));
            if (res == null) return false;
            JSONObject p = res.getJSONObject("p");
            merge(c, p, res.optJSONObject("c"));
            PriceWidget.draw(c);
            if (evaluate(c, alerts, p)) Store.put(c, "alerts", alerts.toString());
            return true;
        } catch (Exception e) { return false; }
    }

    static void fetchAll(Context c) { run(c); }

    static void merge(Context c, JSONObject p, JSONObject ch) {
        try {
            JSONObject old = new JSONObject(Store.get(c, "px", "{}"));
            java.util.Iterator<String> it = p.keys();
            while (it.hasNext()) { String k = it.next(); if (!p.isNull(k)) old.put(k, p.get(k)); }
            Store.put(c, "px", old.toString());
            if (ch != null) {
                JSONObject oc = new JSONObject(Store.get(c, "chg", "{}"));
                java.util.Iterator<String> i2 = ch.keys();
                while (i2.hasNext()) { String k = i2.next(); oc.put(k, ch.get(k)); }
                Store.put(c, "chg", oc.toString());
            }
            Store.put(c, "pxAt", String.valueOf(System.currentTimeMillis()));
        } catch (Exception e) { /* ignore */ }
    }

    /** Same rules as the app page. Returns true when an alert changed. */
    static boolean evaluate(Context c, JSONArray alerts, JSONObject p) throws Exception {
        boolean changed = false;
        boolean rial = "r".equals(Store.get(c, "unit", "t"));
        for (int i = 0; i < alerts.length(); i++) {
            JSONObject a = alerts.getJSONObject(i);
            String s = a.getString("sym");
            if (p.isNull(s)) continue;
            double now = p.getDouble(s);
            String type = a.optString("type", "price"), dir = a.optString("dir", "up");
            boolean rep = a.optBoolean("repeat", false);
            boolean hit;
            if ("pct".equals(type)) {
                double base = a.optDouble("base", 0), pct = a.optDouble("pct", 0);
                if (!(base > 0) || !(pct > 0)) continue;
                double mv = (now / base - 1) * 100;
                hit = "up".equals(dir) ? mv >= pct : "dn".equals(dir) ? mv <= -pct : Math.abs(mv) >= pct;
                if (a.optBoolean("fired", false) && !rep) continue;
                if (hit) {
                    fire(c, a, i, now, rial, (mv >= 0 ? "▲ " : "▼ ") + fmt(Math.abs(mv)) + "٪ تغییر");
                    a.put("fired", true); a.put("firedPx", now); a.put("firedAt", System.currentTimeMillis());
                    if (rep) a.put("base", now);
                    changed = true;
                }
            } else {
                double t = a.getDouble("price");
                hit = "up".equals(dir) ? now >= t : now <= t;
                if (a.optBoolean("fired", false)) {
                    if (rep && !hit && !a.optBoolean("armed", true)) { a.put("armed", true); changed = true; }
                    if (!rep || !a.optBoolean("armed", false)) continue;
                }
                if (hit) {
                    fire(c, a, i, now, rial, ("up".equals(dir) ? "به بالای " : "به زیر ") + fmt(t * (rial && a.optBoolean("ir") ? 10 : 1)) + " رسید");
                    a.put("fired", true); a.put("armed", false); a.put("firedPx", now); a.put("firedAt", System.currentTimeMillis());
                    changed = true;
                }
            }
        }
        return changed;
    }

    static void fire(Context c, JSONObject a, int i, double now, boolean rial, String what) {
        String name = a.optString("name", a.optString("sym"));
        boolean ir = a.optBoolean("ir", false);
        String unit = ir ? (rial ? "ریال" : "تومان") : a.optString("unit", "");
        String msg = name + " " + what + ". قیمت فعلی: " + fmt(now * (ir && rial ? 10 : 1)) + " " + unit;
        Notifier.show(c, (int) (a.optLong("id", i) % 100000), "🔔 هشدار " + name, msg);
    }

    static String fmt(double v) {
        NumberFormat f = NumberFormat.getNumberInstance(new Locale("fa", "IR"));
        double av = Math.abs(v);
        f.setMaximumFractionDigits(av >= 1000 ? 0 : av >= 10 ? 2 : 4);
        return f.format(v);
    }

    static JSONObject fetch(String syms) {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(Store.API + "?c=1&s=" + syms).openConnection();
            h.setConnectTimeout(15000); h.setReadTimeout(15000);
            BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return new JSONObject(sb.toString());
        } catch (Exception e) { return null; } finally { if (h != null) h.disconnect(); }
    }
}
