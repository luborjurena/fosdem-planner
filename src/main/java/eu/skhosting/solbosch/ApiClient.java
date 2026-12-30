package eu.skhosting.solbosch;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/** Blocking GETs. Callers own threading, caching and refresh policy. */
final class ApiClient {
    private static final String DEPARTURES =
            "https://api-management-discovery-production.azure-api.net/api/datasets/stibmivb/rt/WaitingTimes";

    private ApiClient() {}

    static String schedule(String path) throws IOException {
        return get(open(Program.BASE + path, 10000, 15000));
    }

    static Transit departures() throws IOException, JSONException {
        HttpURLConnection connection = open(DEPARTURES, 8000, 12000);
        connection.setRequestProperty("Accept", "application/json");
        return Transit.parse(new JSONObject(get(connection)));
    }

    static List<VehicleReport> vehicles(VehicleProvider provider, String credential)
            throws IOException, JSONException {
        HttpURLConnection connection = open(provider.endpoint, 6000, 8000);
        provider.authenticate(connection, credential);
        return provider.parse(new JSONObject(get(connection)));
    }

    private static HttpURLConnection open(String url, int connectMs, int readMs) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(connectMs);
        connection.setReadTimeout(readMs);
        return connection;
    }

    static String get(HttpURLConnection connection) throws IOException {
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new HttpError(status, connection.getHeaderField("Retry-After"));
            }
            return TextFiles.read(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    static final class HttpError extends IOException {
        final int status;
        private final String retryAfter;

        HttpError(int status, String retryAfter) {
            super("HTTP " + status);
            this.status = status;
            this.retryAfter = retryAfter;
        }

        int retrySeconds(int fallback) {
            if (retryAfter == null) return fallback;
            try {
                return Math.max(1, Integer.parseInt(retryAfter.trim()));
            } catch (NumberFormatException ignored) {
                // Retry-After also allows an absolute HTTP date.
            }
            try {
                long until = ZonedDateTime.parse(retryAfter, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond();
                long seconds = until - System.currentTimeMillis() / 1000;
                return (int) Math.min(Integer.MAX_VALUE, Math.max(1, seconds));
            } catch (DateTimeParseException ignored) {
                return fallback;
            }
        }
    }
}
