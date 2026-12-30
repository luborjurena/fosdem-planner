package eu.skhosting.solbosch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class Transit {
    private static final String FEED = "https://api-management-discovery-production.azure-api.net/api/datasets/stibmivb/rt/WaitingTimes";

    // STIB-MIVB Open Data, GTFS 2026-12-21. WaitingTimes uses numeric point IDs
    // without the trailing platform variant letter found in stops.txt.
    enum Stop {
        ULB("ULB", "3513", "3559", "5407", "5462"),
        JEANNE("Jeanne", "3525", "5468"),
        SOLBOSCH("Solbosch", "5413", "5461"),
        BUYL("Buyl", "2351", "2397", "3480", "3481"),
        CAMBRE("Cambre-Étoile", "5208", "5258"),
        LEGRAND("Legrand", "1046", "1047", "1048", "1049", "1059"),
        IXELLES("Cimetière d’Ixelles", "3514", "3558");

        final String name;
        final List<String> points;

        Stop(String name, String... points) {
            this.name = name;
            this.points = java.util.Arrays.asList(points);
        }

        static Stop forPoint(String id) {
            for (Stop stop : values()) if (stop.points.contains(id)) return stop;
            return null;
        }
    }

    static final class Departure {
        final Stop stop;
        final String line, destination, note;
        final Instant time;
        final String point;

        Departure(Stop stop, String line, String destination, String note, Instant time, String point) {
            this.point = point;
            this.stop = stop;
            this.line = line;
            this.destination = destination;
            this.note = note;
            this.time = time;
        }

        String service() {
            switch (line) {
                case "7": case "8": case "25": case "93": return "Tram " + line;
                case "71": case "72": case "95": return "Bus " + line;
                default: return (line.startsWith("N") ? "Bus " : "Line ") + line;
            }
        }
    }

    final List<Departure> departures = new ArrayList<>();
    final Instant fetched;

    private Transit(JSONArray results, Instant fetched) {
        this.fetched = fetched;
        for (int i = 0; i < results.length(); i++) {
            JSONObject record = results.optJSONObject(i);
            if (record == null) continue;
            Stop stop = Stop.forPoint(record.optString("pointid"));
            if (stop == null) continue;
            try {
                JSONArray times = new JSONArray(record.getString("passingtimes"));
                for (int j = 0; j < times.length(); j++) {
                    JSONObject passage = times.optJSONObject(j);
                    if (passage != null) add(stop, record.optString("pointid"), record.optString("lineid"), passage);
                }
            } catch (JSONException ignored) {
                // A missing prediction for one line must not hide the rest of the board.
            }
        }
        departures.sort(Comparator.comparing(d -> d.time));
    }

    private void add(Stop stop, String point, String line, JSONObject passage) {
        JSONObject destination = passage.optJSONObject("destination");
        if (destination == null || line.isEmpty()) return;
        String direction = destination.optString("fr", destination.optString("nl"));
        JSONObject message = passage.optJSONObject("message");
        String note = message == null ? "" : message.optString("en", message.optString("fr"));
        if (direction.isEmpty() || note.equalsIgnoreCase("Do not embark")) return;
        if (note.equalsIgnoreCase("Theoretical time")) note = "Scheduled";
        try {
            Instant time = OffsetDateTime.parse(passage.optString("expectedArrivalTime")).toInstant();
            departures.add(new Departure(stop, line, direction, note, time, point));
        } catch (DateTimeParseException ignored) {
            // Skip individual passages without a usable timestamp.
        }
    }

    static Transit fetch() throws IOException, JSONException {
        HttpURLConnection connection = (HttpURLConnection) new URL(FEED).openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(12000);
        connection.setRequestProperty("Accept", "application/json");
        try {
            int code = connection.getResponseCode();
            if (code == 429) throw new RateLimitException();
            if (code != 200) throw new IOException("STIB HTTP " + code);
            JSONArray results = new JSONObject(Program.read(connection.getInputStream())).getJSONArray("results");
            if (results.length() == 0) throw new IOException("Empty STIB feed");
            return new Transit(results, Instant.now());
        } finally {
            connection.disconnect();
        }
    }

    static final class RateLimitException extends IOException {}
}
