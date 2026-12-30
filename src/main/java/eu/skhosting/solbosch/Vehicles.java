package eu.skhosting.solbosch;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Matches normalized provider reports to campus routes and builds the map payload. */
final class Vehicles {
    private final JSONObject routes;

    Vehicles(JSONObject routes) {
        this.routes = routes;
    }

    JSONObject positions(List<VehicleReport> vehicles) throws JSONException {
        JSONArray points = new JSONArray();
        JSONObject paths = new JSONObject();
        JSONObject segments = routes.getJSONObject("segments");
        for (VehicleReport report : vehicles) {
            String line = report.line;
            JSONObject directions = segments.optJSONObject(line+":"+report.pointId);
            if (directions == null) continue;
            JSONArray segment = directions.optJSONArray(report.directionId);
            boolean inferred = segment == null;
            if (inferred) segment = commonDirection(directions, report.nextPlatform);
            if (segment == null) continue;
            String shape = segment.getString(0);
            int index = segment.getInt(1);
            JSONObject route = routes.getJSONObject("routes").getJSONObject(shape);
            JSONArray stops = route.getJSONArray("stops");
            JSONArray from = stops.getJSONArray(index);
            JSONArray to = stops.getJSONArray(Math.min(index+1,stops.length()-1));
            double metres = report.metres;
            JSONArray path = route.getJSONArray("path");
            int start = from.getInt(2);
            int end = to.getInt(2);
            boolean hasCoordinates = Double.isFinite(report.lat);
            JSONArray point = locate(path, start, end, metres);
            if (point == null) {
                if (!hasCoordinates) continue;
                point = locate(path, start, end, 0);
            }
            double lat = hasCoordinates ? report.lat : point.getDouble(0);
            double lng = hasCoordinates ? report.lng : point.getDouble(1);
            if (!VehicleReport.nearby(lat, lng)) continue;
            double length = point.getDouble(3);
            double left = Math.max(0,length-metres);
            int seconds = length>0 ? (int)Math.round((to.getInt(3)-from.getInt(3))*left/length) : 0;
            points.put(new JSONObject().put("lat",lat).put("lng",lng)
                    .put("color",report.color).put("uuid",report.uuid).put("delay",report.delaySeconds)
                    .put("angle",point.get(2)).put("line",line).put("shape",shape).put("index",index)
                    .put("left",Math.round(left)).put("seconds",seconds).put("atStop",report.atStop)
                    .put("inferred",inferred));
            if (!paths.has(shape)) paths.put(shape, mapRoute(route));
        }
        return new JSONObject().put("points", points).put("routes", paths);
    }

    private static JSONObject mapRoute(JSONObject route) throws JSONException {
        JSONArray stops = route.getJSONArray("stops");
        JSONArray calls = new JSONArray();
        for (int i = 0; i < stops.length(); i++) {
            JSONArray stop = stops.getJSONArray(i);
            Transit.Stop local = Transit.Stop.forPoint(stop.getString(0));
            calls.put(new JSONObject()
                    .put("name", local == null ? stop.getString(1) : local.name)
                    .put("id", local == null ? "" : local.name())
                    .put("point", local == null ? null : stop.getString(0))
                    .put("vertex", stop.getInt(2)));
        }
        return new JSONObject().put("stops", calls).put("path", route.getJSONArray("path"))
                .put("destination", route.getString("head")).put("bus", route.getBoolean("bus"));
    }

    // Some terminal IDs differ between the live and static feeds. A known next
    // platform can disambiguate a junction. Otherwise require all variants to agree.
    private JSONArray commonDirection(JSONObject directions, String nextPlatform) throws JSONException {
        JSONArray best = null;
        String next = null;
        java.util.Iterator<String> keys = directions.keys();
        while (keys.hasNext()) {
            JSONArray option = directions.getJSONArray(keys.next());
            JSONArray stops = routes.getJSONObject("routes").getJSONObject(option.getString(0)).getJSONArray("stops");
            int i = option.getInt(1)+1;
            if (i>=stops.length()) continue;
            String platform = stops.getJSONArray(i).getString(0);
            if (!nextPlatform.isEmpty() && !nextPlatform.equals(platform)) continue;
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
