package eu.skhosting.solbosch;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import eu.skhosting.solbosch.Program.Talk;

public class BuildingTest {
    @Test public void roomsResolveToCampusMapIds() {
        assertEquals("J", Program.buildingForRoom("Janson"));
        assertEquals("K", Program.buildingForRoom("K.1.105 (La Fontaine)"));
        assertEquals("U", Program.buildingForRoom("UD2.120 (Chavanne)"));
        assertEquals("AW", Program.buildingForRoom("AW1.126"));
    }

    @Test public void offlineJansonTalksAppearInBothBuildingAndTrackFilters() throws Exception {
        String calendar = TextFiles.read(Files.newInputStream(Paths.get("src/main/assets/program.ics")));
        List<Talk> talks = Program.parse(calendar,Collections.emptyMap());
        Agenda agenda = new Agenda();
        agenda.load(talks,Collections.emptySet());
        for (int day : new int[]{30,31}) {
            List<Talk> sessions = agenda.schedule(day,"Main Track","Janson","",null);
            assertFalse(sessions.isEmpty());
            for (Talk t : sessions) assertEquals("J",t.building);
        }
    }
}
