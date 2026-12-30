package eu.skhosting.solbosch;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

final class ScheduleStore {
    private final Context context;
    private final AtomicFile cache;
    private final Map<String, String> speakers = new HashMap<>();

    ScheduleStore(Context context) {
        this.context = context.getApplicationContext();
        cache = new AtomicFile(new File(context.getFilesDir(), "schedule.json"));
    }

    List<Program.Talk> load() throws IOException {
        for (String line : TextFiles.read(context.getAssets().open("speakers.tsv")).split("\n")) {
            String[] pair = line.split("\t", 2);
            if (pair.length == 2) speakers.put(pair[0], pair[1]);
        }
        try {
            JSONObject data = new JSONObject(TextFiles.read(cache.openRead()));
            JSONObject names = data.getJSONObject("speakers");
            for (Iterator<String> it = names.keys(); it.hasNext();) {
                String path = it.next();
                speakers.put(path, names.getString(path));
            }
            return Program.parse(data.getString("calendar"), speakers);
        } catch (IOException | JSONException | RuntimeException ignored) {
            // Version 1.0 stored only the calendar.
        }
        try {
            AtomicFile legacy = new AtomicFile(new File(context.getFilesDir(), "program.ics"));
            return Program.parse(TextFiles.read(legacy.openRead()), speakers);
        } catch (IOException | RuntimeException ignored) {
            return Program.parse(TextFiles.read(context.getAssets().open("program.ics")), speakers);
        }
    }

    List<Program.Talk> refresh() throws IOException, JSONException {
        String calendar = ApiClient.schedule("ical");
        try {
            speakers.putAll(Program.speakers(ApiClient.schedule("events/")));
        } catch (IOException ignored) {
            // A missing speaker page should not prevent room and time updates.
        }
        List<Program.Talk> fresh = Program.parse(calendar, speakers);
        JSONObject data = new JSONObject();
        data.put("calendar", calendar);
        data.put("speakers", new JSONObject(speakers));
        FileOutputStream output = cache.startWrite();
        try {
            output.write(data.toString().getBytes(StandardCharsets.UTF_8));
            cache.finishWrite(output);
        } catch (IOException e) {
            cache.failWrite(output);
            throw e;
        }
        return fresh;
    }
}
