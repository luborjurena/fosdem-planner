package eu.skhosting.solbosch;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;

final class TransitUsage {
    static synchronized void record(SharedPreferences prefs, String source) {
        String day = LocalDate.now(Program.BRUSSELS).toString();
        String key = "usage." + source;
        int today = day.equals(prefs.getString(key+".date","")) ? prefs.getInt(key+".today",0) : 0;
        prefs.edit().putString(key+".date",day).putInt(key+".today",today+1)
                .putInt(key,prefs.getInt(key,0)+1).apply();
    }

    private static String counts(SharedPreferences prefs,String source) {
        String key = "usage." + source;
        String day = LocalDate.now(Program.BRUSSELS).toString();
        int today = day.equals(prefs.getString(key+".date","")) ? prefs.getInt(key+".today",0) : 0;
        return "\n" + today + " today · " + prefs.getInt(key,0) + " total";
    }

    static void show(Context host, SharedPreferences prefs) {
        StringBuilder text = new StringBuilder("Departures").append(counts(prefs,"departures"));
        for (VehicleProvider provider : VehicleProvider.values())
            text.append("\n\n").append(provider.label).append(counts(prefs,provider.name()));
        text.append("\n\nRequests attempted on this device, including failures. Cached results are excluded. Days follow Brussels time.");
        new AlertDialog.Builder(host).setTitle("API usage").setMessage(text)
                .setPositiveButton("Close",null).show();
    }
}
