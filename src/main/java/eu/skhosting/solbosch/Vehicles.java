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

    JSONObject fetch(Context context, String key) throws Exception {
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

    private JSONObject positions(JSONArray results) throws JSONException {
        JSONArray points = new JSONArray();
        JSONObject paths = new JSONObject();
        JSONObject segments = routes.getJSONObject("segments");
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
                JSONObject directions = segments.optJSONObject(line+":"+v.optString("pointId"));
                if (directions == null) continue;
                JSONArray segment = directions.optJSONArray(v.optString("directionId"));
                boolean inferred = segment == null;
                if (inferred) segment = commonDirection(directions);
                if (segment == null) continue;
                String shape = segment.getString(0);
                int index = segment.getInt(1);
                JSONObject route = routes.getJSONObject("routes").getJSONObject(shape);
                JSONArray stops = route.getJSONArray("stops");
                JSONArray from = stops.getJSONArray(index);
                JSONArray to = stops.getJSONArray(Math.min(index+1,stops.length()-1));
                double metres = v.optDouble("distanceFromPoint",-1);
                if (metres<0 || !Double.isFinite(metres)) continue;
                JSONArray point = locate(route.getJSONArray("path"),from.getInt(2),to.getInt(2),metres);
                if (point == null || Math.hypot((point.getDouble(0)-50.8131)*111200,
                        (point.getDouble(1)-4.3824)*70300)>1050) continue;
                double length = point.getDouble(3);
                double left = Math.max(0,length-metres);
                int seconds = length>0 ? (int)Math.round((to.getInt(3)-from.getInt(3))*left/length) : 0;
                points.put(new JSONObject().put("lat",point.getDouble(0)).put("lng",point.getDouble(1))
                        .put("angle",point.get(2)).put("line",line).put("shape",shape).put("index",index)
                        .put("left",Math.round(left)).put("seconds",seconds).put("atStop",metres==0)
                        .put("inferred",inferred));
                if (!paths.has(shape)) {
                    JSONArray calls = new JSONArray();
                    for (int k=0;k<stops.length();k++) {
                        JSONArray call = stops.getJSONArray(k);
                        Transit.Stop local = Transit.Stop.forPoint(call.getString(0));
                        calls.put(new JSONObject().put("name",local==null ? call.getString(1) : local.name)
                                .put("id",local==null ? "" : local.name()).put("vertex",call.getInt(2)));
                    }
                    paths.put(shape,new JSONObject().put("stops",calls).put("path",route.getJSONArray("path"))
                            .put("destination",route.getString("head")).put("bus",route.getBoolean("bus")));
                }
            }
        }
        return new JSONObject().put("points",points).put("routes",paths);
    }

    // Some live terminal IDs differ from GTFS. Use the most frequent variant
    // only if all outbound trips agree on the next platform.
    private JSONArray commonDirection(JSONObject directions) throws JSONException {
        JSONArray best = null;
        String next = null;
        java.util.Iterator<String> keys = directions.keys();
        while (keys.hasNext()) {
            JSONArray option = directions.getJSONArray(keys.next());
            JSONArray stops = routes.getJSONObject("routes").getJSONObject(option.getString(0)).getJSONArray("stops");
            int i = option.getInt(1)+1;
            if (i>=stops.length()) continue;
            String platform = stops.getJSONArray(i).getString(0);
            if (next != null && !next.equals(platform)) return null;
            next = platform;
            if (best==null) best=option;
        }
        return best;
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

    private static JSONArray locate(JSONArray path, int start, int end, double offset) throws JSONException {
        JSONArray a = path.getJSONArray(start);
        double length = 0;
        for (int i=start+1; i<=end; i++) length += distance(path.getJSONArray(i-1),path.getJSONArray(i));
        if (offset>length+45) return null;
        double remaining = Math.min(offset,length);
        Object angle = JSONObject.NULL;
        for (int i=start+1; i<=end; i++) {
            JSONArray b = path.getJSONArray(i);
            double step = distance(a,b);
            if (step>0) angle = bearing(a,b);
            if (step>0 && remaining<=step) {
                double f = remaining/step;
                return new JSONArray().put(a.getDouble(0)*(1-f)+b.getDouble(0)*f)
                        .put(a.getDouble(1)*(1-f)+b.getDouble(1)*f).put(angle).put(length);
            }
            remaining -= step;
            a = b;
        }
        return new JSONArray().put(a.getDouble(0)).put(a.getDouble(1)).put(angle).put(length);
    }
}
