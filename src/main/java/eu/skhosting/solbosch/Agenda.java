package eu.skhosting.solbosch;

import java.text.Normalizer;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.regex.Pattern;
import eu.skhosting.solbosch.Program.Talk;

/** Derived state for the two talk lists. The source schedule is in start-time order. */
final class Agenda {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private final Map<Talk,String> index = new HashMap<>();
    private final List<Talk> plan = new ArrayList<>();
    private final Set<String> conflicts = new HashSet<>();
    private final Map<String,Talk> previous = new HashMap<>();

    static boolean inWindow(Talk talk, ZonedDateTime now, int filter) {
        if (filter == 1) return !talk.start.isAfter(now) && talk.end.isAfter(now);
        if (filter == 2) return talk.start.isAfter(now) && !talk.start.isAfter(now.plusMinutes(15));
        return true;
    }

    Talk previous(Talk talk) { return previous.get(talk.id); }

    private List<Talk> schedule = Collections.emptyList();

    static String normalize(String text) {
        String lower = text.trim().toLowerCase(Locale.ROOT);
        return MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
    }

    void load(List<Talk> talks, Set<String> saved) {
        schedule = talks;
        index.clear();
        for (Talk t : schedule) index.put(t, normalize(t.search));
        rebuildPlan(saved);
    }

    void rebuildPlan(Set<String> saved) {
        plan.clear();
        conflicts.clear();
        previous.clear();
        Talk latestEnd = null;
        for (Talk talk : schedule) {
            if (!saved.contains(talk.id)) continue;
            plan.add(talk);
            if (latestEnd != null && !latestEnd.end.isAfter(talk.start)
                    && latestEnd.start.toLocalDate().equals(talk.start.toLocalDate())
                    && !latestEnd.building.equals(talk.building)) previous.put(talk.id,latestEnd);
            // Any other active interval has already overlapped the longest one.
            if (latestEnd != null && latestEnd.overlaps(talk)) {
                conflicts.add(latestEnd.id);
                conflicts.add(talk.id);
            }
            if (latestEnd == null || latestEnd.end.isBefore(talk.end)) latestEnd = talk;
        }
    }

    int dayForTrack(String track, int current) {
        int result = current;
        for (Talk t : schedule) if (t.track.equals(track)) {
            result = t.start.getDayOfMonth();
            if (result == current) break;
        }
        return result;
    }

    int savedCount() { return plan.size(); }
    int conflictCount() { return conflicts.size(); }
    boolean conflicts(Talk talk) { return conflicts.contains(talk.id); }

    List<Talk> overlaps(Talk talk) {
        List<Talk> matches = new ArrayList<>();
        for (Talk other : plan) if (talk.overlaps(other)) matches.add(other);
        return matches;
    }

    List<Talk> personal(boolean onlyConflicts, ZonedDateTime anchor) {
        List<Talk> visible = new ArrayList<>();
        for (Talk t : plan) if (!onlyConflicts || conflicts(t)) visible.add(t);
        return order(visible, anchor);
    }

    List<Talk> schedule(int day, String track, String room, String query, ZonedDateTime anchor) {
        List<Talk> visible = new ArrayList<>();
        String[] terms = normalize(query).split("\\s+");
        for (Talk t : schedule) {
            if (t.start.getDayOfMonth() != day || (!track.isEmpty() && !track.equals(t.track))
                    || (!room.isEmpty() && !room.equals(t.room))) continue;
            boolean match = true;
            for (String term : terms) if (!index.get(t).contains(term)) { match = false; break; }
            if (match) visible.add(t);
        }
        return order(visible, anchor);
    }

    private List<Talk> order(List<Talk> visible, ZonedDateTime anchor) {
        // Keep ongoing talks together even when shorter simultaneous talks have ended.
        if (anchor != null) visible.sort(Comparator.comparing(t -> t.end.isAfter(anchor)));
        return visible;
    }
}
