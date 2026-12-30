package eu.skhosting.solbosch;

import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

enum VehicleProvider {
    BELGIAN_MOBILITY("Belgian Mobility", "solbosch.vehicle", 20,
            "https://api.belgianmobility.io/api/datasets/stibmivb/rt/VehiclePositions",
            "https://data.belgianmobility.io/en/knowledge-base.html",
            "Primary or secondary key", "bmc-partner-key", "") {
        @Override List<VehicleReport> parse(JSONObject response) throws JSONException {
            JSONArray results = response.getJSONArray("results");
            List<VehicleReport> reports = new ArrayList<>();
            for (int i = 0; i < results.length(); i++) {
                JSONObject row = results.optJSONObject(i);
                if (row == null) continue;
                String line = row.optString("lineid");
                JSONArray fleet;
                try {
                    fleet = new JSONArray(row.getString("vehiclepositions"));
                } catch (JSONException ignored) {
                    // STIB encodes a separate JSON string for every line.
                    continue;
                }
                for (int j = 0; j < fleet.length(); j++) {
                    VehicleReport.add(reports, line, fleet.optJSONObject(j), null);
                }
            }
            return reports;
        }
    },
    MOBILITY_TWIN("MobilityTwin Brussels", "solbosch.vehicle.twin", 20,
            "https://api.mobilitytwin.brussels/stib/vehicle-trip",
            "https://mobilitytwin.brussels/auth/login/",
            "MobilityTwin token", "Authorization", "Bearer ") {
        @Override List<VehicleReport> parse(JSONObject response) throws JSONException {
            JSONArray features = response.getJSONArray("features");
            List<VehicleReport> reports = new ArrayList<>();
            for (int i = 0; i < features.length(); i++) {
                JSONObject feature = features.optJSONObject(i);
                if (feature == null) continue;
                JSONObject geometry = feature.optJSONObject("geometry");
                JSONObject properties = feature.optJSONObject("properties");
                if (properties == null || geometry == null || !"Point".equals(geometry.optString("type"))) continue;
                JSONArray coordinates = geometry.optJSONArray("coordinates");
                if (coordinates == null) continue;
                VehicleReport.add(reports, properties.optString("lineId"), properties, coordinates);
            }
            return reports;
        }
    };

    final String label, keyAlias, endpoint, portal, inputHint;
    final int intervalSeconds;
    private final String header, prefix;

    VehicleProvider(String label, String keyAlias, int intervalSeconds, String endpoint,
                    String portal, String inputHint, String header, String prefix) {
        this.label = label;
        this.keyAlias = keyAlias;
        this.intervalSeconds = intervalSeconds;
        this.endpoint = endpoint;
        this.portal = portal;
        this.inputHint = inputHint;
        this.header = header;
        this.prefix = prefix;
    }

    String normalize(String value) {
        String trimmed = value.trim();
        if (!prefix.isEmpty() && trimmed.regionMatches(true, 0, prefix, 0, prefix.length())) {
            return trimmed.substring(prefix.length()).trim();
        }
        return trimmed;
    }

    void authenticate(HttpURLConnection connection, String credential) {
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty(header, prefix + credential);
    }

    abstract List<VehicleReport> parse(JSONObject response) throws JSONException;
}
