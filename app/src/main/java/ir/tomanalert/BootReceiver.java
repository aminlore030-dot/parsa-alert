package ir.tomanalert;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        PriceWorker.schedule(c);
        try { FastService.apply(c); } catch (Exception e) { /* start not allowed right now */ }
    }
}
