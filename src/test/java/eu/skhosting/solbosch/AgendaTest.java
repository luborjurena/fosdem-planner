package eu.skhosting.solbosch;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import eu.skhosting.solbosch.Program.Talk;

public class AgendaTest {
    private final Agenda agenda = new Agenda();
    private Talk talk(String id, int day, String start, String end) {
        Map<String,String> f = new HashMap<>();
        f.put("UID",id);
        f.put("SUMMARY","Café Linux " + id);
        f.put("LOCATION","K.1");
        f.put("CATEGORIES","Systems");
        f.put("URL",Program.BASE+"event/"+id);
        f.put("DTSTART","202701"+day+"T"+start+"00Z");
        f.put("DTEND","202701"+day+"T"+end+"00Z");
        return new Talk(f,Collections.emptyMap());
    }
    private final Talk a = talk("a",30,"0900","1100");
    private final Talk b = talk("b",30,"0910","0920");
    private final Talk c = talk("c",30,"0920","0950");
    private final Talk d = talk("d",30,"1100","1110");
    private final Talk e = talk("e",31,"0910","0950");
    private final List<Talk> all = Arrays.asList(a,b,c,d,e);
    private final Set<String> saved = new HashSet<>(Arrays.asList("a","b","c","d","e"));
    @Test public void nestedAndTouchingTalks() {
        agenda.load(all,saved);
        assertEquals(3,agenda.conflictCount());
        assertEquals(Arrays.asList(b,c),agenda.overlaps(a));
        assertEquals(Arrays.asList(a,b,c),agenda.personal(true,null));
        saved.remove("a");
        agenda.rebuildPlan(saved);
        assertEquals(0,agenda.conflictCount());
        assertEquals(4,agenda.savedCount());
    }
    @Test public void multiWordSearchAndDay() {
        agenda.load(all,saved);
        assertEquals(Collections.singletonList(e),agenda.schedule(31,"Systems","K.1","LINUX  cafe",null));
        assertTrue(agenda.schedule(30,"","U","",null).isEmpty());
    }
    @Test public void nowIncludesLongerTalkAcrossEndedSlot() {
        agenda.load(all,saved);
        assertEquals(Arrays.asList(b,a,c,d),agenda.schedule(30,"","","",c.start));
    }
    @Test public void singleDayTrackSwitchesOnlyWhenNeeded() {
        agenda.load(Collections.singletonList(e),saved);
        assertEquals(31,agenda.dayForTrack("Systems",30));
        agenda.load(all,saved);
        assertEquals(30,agenda.dayForTrack("Systems",30));
        assertEquals(31,agenda.dayForTrack("Systems",31));
    }

    @Test public void updatedProgramKeepsSelectionsByUid() {
        agenda.load(all,saved);
        Talk later = talk("a",30,"1200","1250");
        agenda.load(Arrays.asList(b,c,d,later,e),saved);
        assertEquals(0,agenda.conflictCount());
        assertTrue(agenda.personal(false,null).contains(later));
    }
}
