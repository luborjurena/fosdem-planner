package eu.skhosting.solbosch;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** A single position before matching it to the bundled GTFS route. */
final class VehicleReport {
    final String line, pointId, directionId, nextPlatform, uuid, color;
    final double metres, lat, lng;
    final boolean atStop;
    final Integer delaySeconds;

    static void add(List<VehicleReport> reports, String line, JSONObject fields, JSONArray coordinates) {
        if (fields == null || line.isEmpty() || fields.isNull("pointId")) return;
        double metres = fields.optDouble("distanceFromPoint", -1);
        if (!Double.isFinite(metres) || metres < 0) return;
        // GeoJSON gives longitude first. STIB supplies only a distance along the segment.
        double lng = coordinates == null ? Double.NaN : coordinates.optDouble(0);
        double lat = coordinates == null ? Double.NaN : coordinates.optDouble(1);
        if (coordinates != null && !nearby(lat, lng)) return;
        reports.add(new VehicleReport(line, fields, metres, lat, lng));
    }

    private VehicleReport(String line, JSONObject fields, double metres, double lat, double lng) {
        this.line = line;
        this.metres = metres;
        this.lat = lat;
        this.lng = lng;
        pointId = fields.optString("pointId");
        directionId = fields.optString("directionId");
        uuid = fields.isNull("uuid") ? "" : fields.optString("uuid");
        String rgb = fields.optString("color");
        color = rgb.matches("#[0-9a-fA-F]{6}") ? rgb : "";
        Object delay = fields.opt("delay");
        delaySeconds = delay instanceof Number ? ((Number) delay).intValue() : null;
        String status = fields.optString("status");
        // GTFS platform IDs may have leading zeroes and a variant letter.
        nextPlatform = "IN_TRANSIT_TO".equals(status) && !fields.isNull("stopId")
                ? fields.optString("stopId").replaceFirst("^0+(?!$)", "").replaceFirst("[A-Z]+$", "")
                : "";
        atStop = "STOPPED_AT".equals(status) || (metres == 0 && !"IN_TRANSIT_TO".equals(status));
    }

    static boolean nearby(double lat, double lng) {
        return Math.hypot((lat - 50.8131) * 111200, (lng - 4.3824) * 70300) <= 1050;
    }
}
