package eu.skhosting.solbosch;

import java.time.Instant;
import java.util.List;
import eu.skhosting.solbosch.Program.Talk;

final class PlanCalendar {
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;")
                .replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n");
    }

    // RFC 5545 folds at 75 UTF-8 bytes, including the continuation space.
    private static void line(StringBuilder out, String text) {
        int bytes = 0;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            int size = cp <= 127 ? 1 : cp <= 2047 ? 2 : cp <= 65535 ? 3 : 4;
            if (bytes + size > 75) {
                out.append("\r\n ");
                bytes = 1;
            }
            out.appendCodePoint(cp);
            bytes += size;
            i += Character.charCount(cp);
        }
        out.append("\r\n");
    }

    static String export(List<Talk> plan, Instant now) {
        StringBuilder out = new StringBuilder();
        line(out, "BEGIN:VCALENDAR");
        line(out, "VERSION:2.0");
        line(out, "PRODID:-//skHosting.eu//FOSDEM 2027 Planner//EN");
        line(out, "X-WR-CALNAME:FOSDEM 2027 · My plan");
        String stamp = Program.UTC.format(now.atZone(java.time.ZoneOffset.UTC));
        for (Talk t : plan) {
            line(out, "BEGIN:VEVENT");
            line(out, "UID:" + escape(t.id));
            line(out, "DTSTAMP:" + stamp);
            line(out, "DTSTART:" + Program.UTC.format(t.start.withZoneSameInstant(java.time.ZoneOffset.UTC)));
            line(out, "DTEND:" + Program.UTC.format(t.end.withZoneSameInstant(java.time.ZoneOffset.UTC)));
            line(out, "SUMMARY:" + escape(t.title));
            line(out, "LOCATION:" + escape(t.room + ", ULB Solbosch, Brussels"));
            line(out, "DESCRIPTION:" + escape(t.speaker + "\n" + t.track + "\n" + t.description));
            line(out, "URL:" + t.url);
            line(out, "END:VEVENT");
        }
        line(out, "END:VCALENDAR");
        return out.toString();
    }
}
