package ir.tomanalert;

import android.content.Context;
import android.content.SharedPreferences;

final class Store {
    static final String API = "https://alert.aminlore030.workers.dev/pub/prices";
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("app", Context.MODE_PRIVATE); }
    static String get(Context c, String k, String d) { return sp(c).getString(k, d); }
    static void put(Context c, String k, String v) { sp(c).edit().putString(k, v).apply(); }
}
