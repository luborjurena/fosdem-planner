package eu.skhosting.solbosch;

import android.content.res.AssetManager;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Used on the live map's single worker, including across tab changes. */
final class VehicleFeed {
    private final AssetManager assets;
    private final SharedPreferences prefs;
    private Vehicles routes;
    private Snapshot last;

    VehicleFeed(AssetManager assets, SharedPreferences prefs) {
        this.prefs = prefs;
        this.assets = assets;
    }

    static final class Snapshot {
        final VehicleProvider provider;
        final int count;
        final String payload;
        final long refreshAt;

        Snapshot(VehicleProvider provider, JSONObject data, int interval) throws JSONException {
            this.provider = provider;
            count = data.getJSONArray("points").length();
            data.put("source", provider.label);
            data.put("date", LocalDate.now(Program.BRUSSELS).toString());
            data.put("updatedAt", System.currentTimeMillis());
            data.put("interval",interval);
            payload = data.toString();
            refreshAt = SystemClock.elapsedRealtime() + interval * 1000L;
        }
    }

    void invalidate() {
        last = null;
    }

    Snapshot load(VehicleProvider provider, String credential) throws IOException, JSONException {
        if (last != null && last.provider == provider && SystemClock.elapsedRealtime() < last.refreshAt) {
            return last;
        }
        if (routes == null) {
            String asset = TextFiles.read(assets.open("vehicle-routes.json"));
            routes = new Vehicles(new JSONObject(asset));
        }
        TransitUsage.record(prefs,provider.name());
        List<VehicleReport> reports = ApiClient.vehicles(provider, credential);
        last = new Snapshot(provider, routes.positions(reports), prefs.getInt("interval."+provider.name(),provider.intervalSeconds));
        return last;
    }
}
