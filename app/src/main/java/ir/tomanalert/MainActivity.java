package ir.tomanalert;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Notifier.ensure(this);
        PriceWorker.schedule(this);
        try { FastService.apply(this); } catch (Exception e) { }
        web = new WebView(this);
        web.setBackgroundColor(0xFF0B1020);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                startActivity(new Intent(Intent.ACTION_VIEW, u));
                return true;
            }
        });
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("window.back&&window.back()", v -> { if (!"true".equals(v)) MainActivity.super.onBackPressed(); });
    }

    final class Bridge {
        @JavascriptInterface public String getAlerts() { return Store.get(MainActivity.this, "alerts", "[]"); }
        @JavascriptInterface public void saveAlerts(String json) { Store.put(MainActivity.this, "alerts", json); }
        @JavascriptInterface public String version() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; } }
        @JavascriptInterface public void notify(int id, String title, String text) { Notifier.show(MainActivity.this, id, title, text); }
        @JavascriptInterface public boolean canNotify() {
            return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        @JavascriptInterface public void askNotify() {
            if (Build.VERSION.SDK_INT >= 33) runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1));
        }
        @JavascriptInterface public void checkNow() { new Thread(() -> Checker.run(MainActivity.this)).start(); }
        @JavascriptInterface public void batterySettings() {
            try { startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) { }
        }
        @JavascriptInterface public String getPref(String k, String d) { return Store.get(MainActivity.this, "u_" + k, d); }
        @JavascriptInterface public void setPref(String k, String v) {
            Store.put(MainActivity.this, "u_" + k, v);
            if ("unit".equals(k)) { Store.put(MainActivity.this, "unit", v); PriceWidget.draw(MainActivity.this); }
            if ("fast".equals(k)) runOnUiThread(() -> { try { FastService.apply(MainActivity.this); } catch (Exception e) { } });
        }
        @JavascriptInterface public String evalNow(String p) {
            synchronized (Checker.class) {
                try {
                    org.json.JSONArray al = new org.json.JSONArray(Store.get(MainActivity.this, "alerts", "[]"));
                    if (Checker.evaluate(MainActivity.this, al, new org.json.JSONObject(p))) Store.put(MainActivity.this, "alerts", al.toString());
                    return al.toString();
                } catch (Exception e) { return Store.get(MainActivity.this, "alerts", "[]"); }
            }
        }
        @JavascriptInterface public void pushPrices(String p, String c) {
            try { Checker.merge(MainActivity.this, new org.json.JSONObject(p), c == null || c.isEmpty() ? null : new org.json.JSONObject(c)); PriceWidget.draw(MainActivity.this); } catch (Exception e) { }
        }
    }
}
