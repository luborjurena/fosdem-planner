package eu.skhosting.solbosch;

import android.content.Context;
import org.json.*;
import java.net.*;
import java.io.*;

final class Vehicles {
    private static final String URL_POSITIONS =
            "https://api.belgianmobility.io/api/datasets/stibmivb/rt/VehiclePositions";
    private JSONObject routes;

    static final class Rejected extends IOException {
        final int status;
        Rejected(int status) { this.status = status; }
    }

    JSONArray fetch(Context context, String key) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(URL_POSITIONS).openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setUseCaches(false);
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("bmc-partner-key", key);
        try {
            int code = conn.getResponseCode();
            if (code == 401 || code == 403) throw new Rejected(code);
            if (code == 429) throw new Transit.RateLimitException();
            if (code != 200) throw new IOException();
            JSONArray results = new JSONObject(Program.read(conn.getInputStream())).getJSONArray("results");
            if (routes == null) routes = new JSONObject(Program.read(context.getAssets().open("vehicle-routes.json")));
            return positions(results);
        } finally {
            conn.disconnect();
        }
    }

    private JSONArray positions(JSONArray results) throws JSONException {
        JSONArray out = new JSONArray();
        for (int i=0; i<results.length(); i++) {
            JSONObject row = results.optJSONObject(i);
            if (row == null) continue;
            String line = row.optString("lineid");
            JSONArray fleet;
            try { fleet = new JSONArray(row.getString("vehiclepositions")); }
            catch (JSONException e) { continue; }
            for (int j=0; j<fleet.length(); j++) {
                JSONObject v = fleet.optJSONObject(j);
                if (v == null) continue;
                JSONObject directions = routes.optJSONObject(line+":"+v.optString("pointId"));
                if (directions == null) continue;
                JSONArray route = directions.optJSONArray(v.optString("directionId"));
                // Some terminal IDs differ from GTFS. Use the common outbound
                // segment only if the platform has a single direction of travel.
                if (route == null) {
                    route = directions.getJSONArray(directions.keys().next());
                    JSONArray path = route.getJSONArray(1);
                    java.util.Iterator<String> keys = directions.keys();
                    while (keys.hasNext() && path.length()>1) {
                        JSONArray other = directions.getJSONArray(keys.next()).getJSONArray(1);
                        if (other.length()>1 && distance(path.getJSONArray(path.length()-1),
                                other.getJSONArray(other.length()-1))>80) {
                            route = null;
                            break;
                        }
                    }
                    if (route == null) continue;
                }
                double metres = v.optDouble("distanceFromPoint",-1);
                if (metres<0 || !Double.isFinite(metres)) continue;
                JSONArray point = locate(route.getJSONArray(1),metres);
                if (point == null || Math.hypot((point.getDouble(0)-50.8131)*111200,
                        (point.getDouble(1)-4.3824)*70300)>1050) continue;
                out.put(point.put(line).put(route.getString(0)).put(route.getBoolean(2)));
            }
        }
        return out;
    }

    private static double distance(JSONArray a, JSONArray b) throws JSONException {
        return Math.hypot((a.getDouble(0)-b.getDouble(0))*111200,
                (a.getDouble(1)-b.getDouble(1))*70300);
    }

    // Clockwise from north, using local metres per degree in Brussels.
    private static double bearing(JSONArray a, JSONArray b) throws JSONException {
        return Math.toDegrees(Math.atan2((b.getDouble(1)-a.getDouble(1))*70300,
                (b.getDouble(0)-a.getDouble(0))*111200));
    }

    private static JSONArray locate(JSONArray path, double remaining) throws JSONException {
        JSONArray a = path.getJSONArray(0);
        Object angle = JSONObject.NULL;
        for (int i=1; i<path.length(); i++) {
            JSONArray b = path.getJSONArray(i);
            double length = distance(a,b);
            if (length>0) angle = bearing(a,b);
            if (length>0 && remaining<=length) {
                double f = remaining/length;
                return new JSONArray().put(a.getDouble(0)*(1-f)+b.getDouble(0)*f)
                        .put(a.getDouble(1)*(1-f)+b.getDouble(1)*f).put(angle);
            }
            remaining -= length;
            a = b;
        }
        return remaining<=45 ? new JSONArray().put(a.getDouble(0)).put(a.getDouble(1)).put(angle) : null;
    }
}
