package eu.skhosting.solbosch;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.util.*;
import org.json.*;
import eu.skhosting.solbosch.Program.Talk;

/** Keeps a small, reboot-safe copy of saved times independently of the full calendar. */
public final class PlanAlerts extends BroadcastReceiver {
    static final String OPEN = "eu.skhosting.solbosch.PLAN";
    private static final String ALARM = "eu.skhosting.solbosch.REMINDER";
    private static final int JOB = 2027;
    private static final String CHANNEL = "plan";
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("planner", Context.MODE_PRIVATE);
    }

    static JSONObject snapshot(List<Talk> talks, Set<String> saved) throws JSONException {
        JSONObject data = new JSONObject();
        for (Talk t : talks) {
            if (saved.contains(t.id)) {
                data.put(t.id,new JSONObject().put("title",t.title).put("room",t.room)
                        .put("start",t.start.toInstant().toEpochMilli()).put("end",t.end.toInstant().toEpochMilli()));
            }
        }
        return data;
    }

    private static String time(JSONObject item, String field) {
        return Instant.ofEpochMilli(item.optLong(field)).atZone(Program.BRUSSELS)
                .format(java.time.format.DateTimeFormatter.ofPattern("dd MMM HH:mm", Locale.ENGLISH));
    }

    static String changes(JSONObject before, JSONObject after, Set<String> saved) {
        List<String> messages = new ArrayList<>();
        for (String id : saved) {
            JSONObject old = before.optJSONObject(id);
            JSONObject next = after.optJSONObject(id);
            if (old == null) continue;
            String title = old.optString("title");
            if (next == null) {
                messages.add(title + "\nRemoved from the schedule · " + time(old,"start"));
                continue;
            }
            List<String> diff = new ArrayList<>();
            if (!old.optString("room").equals(next.optString("room")))
                diff.add(old.optString("room") + " → " + next.optString("room"));
            for (String field : new String[]{"start","end"}) {
                if (old.optLong(field) != next.optLong(field))
                    diff.add((field.equals("start") ? "Start " : "End ") + time(old,field) + " → " + time(next,field));
            }
            if (!diff.isEmpty()) messages.add(title + "\n" + String.join("\n",diff));
        }
        return String.join("\n\n",messages);
    }

    static synchronized void update(Context c, List<Talk> talks, boolean fresh) {
        SharedPreferences p = prefs(c);
        Set<String> saved = p.getStringSet("saved", Collections.emptySet());
        try {
            JSONObject previous = new JSONObject(p.getString("planSnapshot","{}"));
            JSONObject current = snapshot(talks, saved);
            // A local edit must not undo newer times from a background check.
            if (!fresh) {
                for (String id : saved) {
                    if (previous.has(id)) current.put(id,previous.get(id));
                }
            }
            String message = fresh ? changes(previous,current,saved) : "";
            SharedPreferences.Editor edit = p.edit().putString("planSnapshot",current.toString());
            if (fresh) edit.putLong("scheduleChecked",System.currentTimeMillis());
            if (!message.isEmpty()) {
                String pending = p.getString("planChanges","");
                edit.putString("planChanges",message + (pending.isEmpty() ? "" : "\n\n" + pending));
            }
            edit.apply();
            if (!message.isEmpty() && p.getBoolean("watch",false)) post(c,"updates","My plan changed",message);
            schedule(c,current,false);
        } catch (JSONException ignored) { }
    }

    static void configure(Context c) {
        SharedPreferences p = prefs(c);
        JobScheduler jobs = c.getSystemService(JobScheduler.class);
        boolean watch = p.getBoolean("watch",false) && !p.getStringSet("saved",Collections.emptySet()).isEmpty();
        if (watch && jobs.getPendingJob(JOB)==null) {
            jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,ScheduleCheck.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
                    .setPeriodic(Duration.ofMinutes(30).toMillis()).build());
        } else if (!watch) jobs.cancel(JOB);
        restore(c,false);
    }

    private static synchronized void restore(Context c, boolean deliver) {
        try {
            schedule(c,new JSONObject(prefs(c).getString("planSnapshot","{}")),deliver);
        } catch (JSONException ignored) { }
    }

    // One alarm covers all talks at the same time and avoids Android's per-app alarm cap.
    private static void schedule(Context c, JSONObject plan, boolean deliver) {
        SharedPreferences p = prefs(c);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        PendingIntent alarm = PendingIntent.getBroadcast(c,0,new Intent(c,PlanAlerts.class).setAction(ALARM),
                PendingIntent.FLAG_IMMUTABLE);
        int minutes = p.getInt("reminder",0);
        if (minutes == 0) {
            alarms.cancel(alarm);
            return;
        }
        long now = System.currentTimeMillis();
        long next = Long.MAX_VALUE;
        SharedPreferences.Editor edit = p.edit();
        for (Iterator<String> it = plan.keys(); it.hasNext();) {
            String id = it.next();
            JSONObject event = plan.optJSONObject(id);
            if (event == null) continue;
            long start = event.optLong("start");
            if (start <= now || p.getLong("sent."+id,0)==start) continue;
            long trigger = start - minutes * 60000L;
            if (trigger <= now && deliver) {
                post(c,id,event.optString("title"),time(event,"start")+" · "+event.optString("room"));
                edit.putLong("sent."+id,start);
            } else next = Math.min(next, Math.max(trigger,now+1000));
        }
        edit.apply();
        if (next == Long.MAX_VALUE) {
            alarms.cancel(alarm);
            return;
        }
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,alarm);
                return;
            } catch (SecurityException ignored) { /* Access changed while scheduling. */ }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,alarm);
    }

    private static void post(Context c,String tag,String title,String body) {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        if (!manager.areNotificationsEnabled()) return;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"My plan",NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_saved)
                .setContentTitle(title).setContentText(body).setContentIntent(open).setAutoCancel(true)
                .setStyle(new Notification.BigTextStyle().bigText(body)).build();
        try { manager.notify(tag,1,notification); } catch (SecurityException ignored) { }
    }

    @Override public void onReceive(Context context, Intent intent) {
        restore(context,ALARM.equals(intent.getAction()));
    }
}
