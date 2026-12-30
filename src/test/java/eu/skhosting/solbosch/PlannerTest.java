package eu.skhosting.solbosch;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import eu.skhosting.solbosch.Program.Talk;

public class PlannerTest {
    private static String event(String id, String room, String start) {
        return "BEGIN:VEVENT\nUID:"+id+"\nSUMMARY:Café\\, API\\; test\nLOCATION:"+room
                +"\nCATEGORIES:Systems\nURL:"+Program.BASE+"event/"+id+"/"
                +"\nDTSTART:20270130T"+start+"00Z\nDTEND:20270130T113000Z"
                +"\nDESCRIPTION:"+String.join("",Collections.nCopies(32,"ž🐧"))+"\nEND:VEVENT\n";
    }

    private static List<Talk> parse(String events) {
        return Program.parse("BEGIN:VCALENDAR\n"+events+"END:VCALENDAR\n",Collections.emptyMap());
    }

    private final Talk first = parse(event("a","Janson","0900")).get(0);

    @Test public void timeWindowsMeetAtStart() {
        assertTrue(Agenda.inWindow(first,first.start,1));
        assertFalse(Agenda.inWindow(first,first.end,1));
        assertFalse(Agenda.inWindow(first,first.start,2));
        assertTrue(Agenda.inWindow(first,first.start.minusMinutes(15),2));
        assertFalse(Agenda.inWindow(first,first.start.minusMinutes(15).minusSeconds(1),2));
    }

    @Test public void transferUsesLastSavedBuilding() {
        Talk later = parse(event("b","K.1","1130").replace("113000Z\nDESCRIPTION","120000Z\nDESCRIPTION")).get(0);
        Agenda agenda = new Agenda();
        agenda.load(Arrays.asList(first,later),new HashSet<>(Arrays.asList("a","b")));
        assertSame(first,agenda.previous(later));
        agenda.rebuildPlan(Collections.singleton("b"));
        assertNull(agenda.previous(later));
    }

    @Test public void detectsChangesOnlyForSavedTalks() throws Exception {
        Set<String> saved = new HashSet<>(Arrays.asList("a","b"));
        JSONObject before = PlanAlerts.snapshot(parse(event("a","Janson","0900")
                +event("b","AW.1","0900")+event("other","K.1","0930")),saved);
        assertEquals(2,before.length());
        assertEquals("",PlanAlerts.changes(before,before,saved));
        String cancelled = "BEGIN:VEVENT\nUID:b\nSTATUS:CANCELLED\nEND:VEVENT\n";
        JSONObject after = PlanAlerts.snapshot(parse(event("a","K.1","0915")+cancelled),saved);
        String diff = PlanAlerts.changes(before,after,saved);
        assertTrue(diff.contains("Janson → K.1"));
        assertTrue(diff.contains("10:00 → 30 Jan 10:15"));
        assertTrue(diff.contains("Removed from the schedule"));
        assertEquals("",PlanAlerts.changes(after,after,saved));
    }

    @Test public void exportPreservesUnicodeAndUtc() {
        String text = PlanCalendar.export(Collections.singletonList(first),Instant.EPOCH);
        for (String line : text.split("\r\n")) assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= 75);
        assertTrue(text.contains("DTSTART:20270130T090000Z\r\n"));
        assertTrue(text.contains("SUMMARY:Café\\, API\\; test\r\n"));
        assertTrue(text.replace("\r\n ","").contains(first.description));
        assertTrue(text.endsWith("END:VCALENDAR\r\n"));
    }
}
