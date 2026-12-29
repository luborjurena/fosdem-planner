package eu.skhosting.solbosch;

import android.text.Html;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

final class Program {
    static final String BASE = "https://fosdem.org/2027/schedule/";
    static final ZoneId BRUSSELS = ZoneId.of("Europe/Brussels");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmssX");

    static String buildingForRoom(String room) {
        // Janson has no numeric room prefix in the FOSDEM calendar.
        if ("Janson".equalsIgnoreCase(room)) return "J";
        if (room.startsWith("U")) return "U"; // UA, UB and UD are wings of U.
        return room.split("[.0-9]", 2)[0];
    }

    static final class Talk {
        final String id, title, room, building, track, speaker, description, url, search;
        final ZonedDateTime start, end;

        Talk(Map<String,String> fields, Map<String,String> speakers) {
            id = fields.get("UID");
            title = fields.get("SUMMARY");
            room = fields.get("LOCATION").split(",")[0].trim();
            building = buildingForRoom(room);
            track = fields.get("CATEGORIES");
            description = fields.getOrDefault("DESCRIPTION", "");
            url = fields.get("URL");
            speaker = speakers.getOrDefault(URI.create(url).getPath(), "");
            start = Instant.from(UTC.parse(fields.get("DTSTART"))).atZone(BRUSSELS);
            end = Instant.from(UTC.parse(fields.get("DTEND"))).atZone(BRUSSELS);
            if (id == null || title == null || track == null || !start.isBefore(end)
                    || !url.startsWith(BASE + "event/")) throw new IllegalArgumentException();
            search = String.join(" ", title, track, speaker, room).toLowerCase(Locale.ROOT);
        }

        String time() { return TIME.format(start) + " – " + TIME.format(end); }
        boolean overlaps(Talk other) {
            return !id.equals(other.id) && start.isBefore(other.end) && other.start.isBefore(end);
        }
    }

    static String read(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
            StringBuilder result = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line).append('\n');
                if (result.length() > 12000000) throw new IOException("Response too large");
            }
            return result.toString();
        }
    }

    static String download(String path) throws IOException {
        HttpURLConnection connection = (HttpURLConnection)new URL(BASE + path).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        try {
            if (connection.getResponseCode() != 200) throw new IOException();
            return read(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    static Map<String,String> speakers(String html) {
        Map<String,String> names = new HashMap<>();
        Matcher rows = Pattern.compile("<td><a href=\"(/2027/schedule/event/[^\"]+)\">.*?</td>\\s*<td>(.*?)</td>", Pattern.DOTALL).matcher(html);
        while (rows.find()) {
            names.put(rows.group(1), Html.fromHtml(rows.group(2), Html.FROM_HTML_MODE_COMPACT).toString().trim());
        }
        return names;
    }

    static List<Talk> parse(String calendar, Map<String,String> speakers) {
        List<Talk> talks = new ArrayList<>();
        Map<String,String> fields = new HashMap<>();
        Set<String> ids = new HashSet<>();
        for (String line : calendar.replaceAll("\n[ \t]", "").split("\n")) {
            if (line.equals("BEGIN:VEVENT")) fields.clear();
            else if (line.equals("END:VEVENT")) {
                Talk talk = new Talk(fields, speakers);
                if (ids.add(talk.id)) talks.add(talk);
            } else {
                int split = line.indexOf(':');
                if (split > 0) {
                    String name = line.substring(0, split).split(";")[0];
                    String value = line.substring(split + 1).replace("\\n", "\n")
                            .replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\");
                    fields.put(name, value);
                }
            }
        }
        if (talks.isEmpty() || !calendar.trim().endsWith("END:VCALENDAR")) throw new IllegalArgumentException();
        talks.sort(Comparator.comparing((Talk t) -> t.start).thenComparing(t -> t.title));
        return talks;
    }
}
