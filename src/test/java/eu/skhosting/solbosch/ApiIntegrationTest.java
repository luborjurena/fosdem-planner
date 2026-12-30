package eu.skhosting.solbosch;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class ApiIntegrationTest {
    private static final class Connection extends HttpURLConnection {
        boolean closed;

        Connection(String url, int status) throws Exception {
            super(new URL(url));
            responseCode = status;
        }

        @Override public int getResponseCode() { return responseCode; }
        @Override public String getHeaderField(String name) { return "Retry-After".equals(name) ? "90" : null; }
        @Override public InputStream getInputStream() {
            return new ByteArrayInputStream("one\r\ntwo\r".getBytes(StandardCharsets.UTF_8));
        }
        @Override public void connect() {}
        @Override public void disconnect() { closed = true; }
        @Override public boolean usingProxy() { return false; }
    }

    @Test public void credentialsStayWithTheirProvider() throws Exception {
        VehicleProvider stib = VehicleProvider.BELGIAN_MOBILITY;
        VehicleProvider twin = VehicleProvider.MOBILITY_TWIN;
        assertEquals("solbosch.vehicle", stib.keyAlias);
        assertEquals("solbosch.vehicle.twin", twin.keyAlias);
        Connection first = new Connection(stib.endpoint, 200);
        Connection second = new Connection(twin.endpoint, 200);
        stib.authenticate(first, "primary");
        twin.authenticate(second, twin.normalize(" Bearer test-token "));
        assertEquals("api.belgianmobility.io", first.getURL().getHost());
        assertEquals("primary", first.getRequestProperty("bmc-partner-key"));
        assertNull(first.getRequestProperty("Authorization"));
        assertEquals("api.mobilitytwin.brussels", second.getURL().getHost());
        assertEquals("Bearer test-token", second.getRequestProperty("Authorization"));
        assertNull(second.getRequestProperty("bmc-partner-key"));
        assertFalse(first.getInstanceFollowRedirects());
        assertFalse(second.getInstanceFollowRedirects());
    }

    @Test public void closesConnectionsAndPreservesRetryAfter() throws Exception {
        Connection ok = new Connection(Program.BASE, 200);
        assertEquals("one\ntwo\n", ApiClient.get(ok));
        assertTrue(ok.closed);
        for (int status : new int[]{401, 403, 429, 503}) {
            Connection failed = new Connection(Program.BASE, status);
            ApiClient.HttpError error = assertThrows(ApiClient.HttpError.class, () -> ApiClient.get(failed));
            assertEquals(status, error.status);
            assertEquals(90, error.retrySeconds(300));
            assertTrue(failed.closed);
        }
        assertEquals(300, new ApiClient.HttpError(429, "invalid").retrySeconds(300));
    }

    @Test public void feedsUseTheSameRouteButKeepProviderPositionAndStatus() throws Exception {
        JSONObject fields = new JSONObject().put("pointId", "5462").put("directionId", "6361")
                .put("distanceFromPoint", 0);
        JSONObject row = new JSONObject().put("lineid", "8")
                .put("vehiclepositions", new JSONArray().put(fields).toString());
        JSONObject response = new JSONObject().put("results", new JSONArray().put(new JSONObject()).put(row));
        List<VehicleReport> stib = VehicleProvider.BELGIAN_MOBILITY.parse(response);

        fields.put("lineId", "8").put("uuid", "test-run").put("delay", -61).put("status", "IN_TRANSIT_TO");
        JSONObject geometry = new JSONObject().put("type", "Point")
                .put("coordinates", new JSONArray().put(4.3843).put(50.8136));
        JSONObject feature = new JSONObject().put("geometry", geometry).put("properties", fields);
        JSONObject geo = new JSONObject().put("features", new JSONArray().put(JSONObject.NULL).put(feature));
        List<VehicleReport> twin = VehicleProvider.MOBILITY_TWIN.parse(geo);
        assertEquals(1, stib.size());
        assertEquals(1, twin.size());
        assertTrue(stib.get(0).atStop);
        assertFalse(twin.get(0).atStop);
        assertFalse(fields.has("coordinates"));

        String asset = TextFiles.read(Files.newInputStream(Paths.get("src/main/assets/vehicle-routes.json")));
        Vehicles routes = new Vehicles(new JSONObject(asset));
        JSONObject a = routes.positions(stib).getJSONArray("points").getJSONObject(0);
        JSONObject b = routes.positions(twin).getJSONArray("points").getJSONObject(0);
        assertEquals(a.getString("shape"), b.getString("shape"));
        assertEquals(50.8136, b.getDouble("lat"), 0.000001);
        assertEquals(4.3843, b.getDouble("lng"), 0.000001);
        assertEquals("test-run", b.getString("uuid"));
        assertEquals(-61, b.getInt("delay"));
        assertTrue(a.isNull("delay"));
        geometry.put("coordinates", new JSONArray().put(4.35).put(50.85));
        assertTrue(VehicleProvider.MOBILITY_TWIN.parse(geo).isEmpty());
    }

    @Test public void nextPlatformDisambiguatesTramEightAtJeanne() throws Exception {
        JSONObject fields = new JSONObject().put("lineId", "8").put("pointId", "5468")
                .put("directionId", "9990").put("distanceFromPoint", 332)
                .put("status", "IN_TRANSIT_TO").put("stopId", "03481F");
        JSONArray coordinates = new JSONArray().put(4.3801).put(50.8171);
        List<VehicleReport> reports = new java.util.ArrayList<>();
        VehicleReport.add(reports, "8", fields, coordinates);
        String asset = TextFiles.read(Files.newInputStream(Paths.get("src/main/assets/vehicle-routes.json")));
        Vehicles routes = new Vehicles(new JSONObject(asset));
        JSONObject data = routes.positions(reports);
        JSONObject tram = data.getJSONArray("points").getJSONObject(0);
        assertTrue(tram.getBoolean("inferred"));
        JSONObject route = data.getJSONObject("routes").getJSONObject(tram.getString("shape"));
        assertEquals("LOUISE", route.getString("destination"));
        assertEquals("BUYL", route.getJSONArray("stops").getJSONObject(tram.getInt("index")+1).getString("id"));

        fields.put("status", "STOPPED_AT").put("stopId", "5468");
        reports.clear();
        VehicleReport.add(reports, "8", fields, coordinates);
        assertEquals(0, routes.positions(reports).getJSONArray("points").length());
    }

    @Test public void tramsFromRoffiaenUseDifferentBuylPlatforms() throws Exception {
        JSONObject asset = new JSONObject(TextFiles.read(Files.newInputStream(Paths.get("src/main/assets/vehicle-routes.json"))));
        Vehicles routes = new Vehicles(asset);
        for (String line : new String[]{"7","25"}) {
            String platform = line.equals("7") ? "3481" : "2397";
            JSONObject fields = new JSONObject().put("pointId","5200").put("distanceFromPoint",100)
                    .put("status","IN_TRANSIT_TO").put("stopId",platform);
            List<VehicleReport> reports = new java.util.ArrayList<>();
            VehicleReport.add(reports,line,fields,null);
            JSONObject data = routes.positions(reports);
            JSONObject tram = data.getJSONArray("points").getJSONObject(0);
            JSONObject route = data.getJSONObject("routes").getJSONObject(tram.getString("shape"));
            JSONObject next = route.getJSONArray("stops").getJSONObject(tram.getInt("index")+1);
            assertEquals("BUYL",next.getString("id"));
            assertEquals(platform,next.getString("point"));
        }
    }

    @Test public void departuresKeepUsableRowsWhenAnotherLineIsMalformed() throws Exception {
        JSONObject passage = new JSONObject().put("destination", new JSONObject().put("fr", "LOUISE"))
                .put("expectedArrivalTime", "2026-12-30T09:00:00+01:00");
        JSONObject row = new JSONObject().put("pointid", "5462").put("lineid", "8")
                .put("passingtimes", new JSONArray().put(passage).toString());
        JSONArray results = new JSONArray().put(new JSONObject().put("pointid", "5462")).put(row);
        Transit board = Transit.parse(new JSONObject().put("results", results));
        assertEquals(1, board.departures.size());
        assertEquals(Transit.Stop.ULB, board.departures.get(0).stop);
        assertEquals("LOUISE", board.departures.get(0).destination);
    }
}
