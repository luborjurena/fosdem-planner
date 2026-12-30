package eu.skhosting.solbosch;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.SharedPreferences;
import android.os.Handler;
import java.time.*;
import java.util.Collections;
import java.util.List;

public final class ScheduleCheck extends JobService {
    private final Handler main = new Handler(android.os.Looper.getMainLooper());
    private Thread check;

    @Override public boolean onStartJob(JobParameters params) {
        SharedPreferences prefs = getSharedPreferences("planner",MODE_PRIVATE);
        LocalDate today = LocalDate.now(Program.BRUSSELS);
        if (today.isAfter(LocalDate.of(2027,1,31))) {
            prefs.edit().putBoolean("watch",false).apply();
            PlanAlerts.configure(this);
            return false;
        }
        long interval = today.isBefore(LocalDate.of(2027,1,30)) ? 12*3600000L : 25*60000L;
        long age = System.currentTimeMillis() - prefs.getLong("scheduleChecked",0);
        if (age >= 0 && age < interval) return false;
        check = new Thread(() -> {
            Thread task = Thread.currentThread();
            try {
                List<Program.Talk> data = Program.parse(ApiClient.schedule("ical"),Collections.emptyMap());
                main.post(() -> {
                    if (check != task) return;
                    if (prefs.getBoolean("watch",false)) PlanAlerts.update(this,data,true);
                    jobFinished(params,false);
                });
            } catch (Exception e) {
                main.post(() -> { if (check == task) jobFinished(params,false); });
            }
        });
        check.start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (check != null) check.interrupt();
        check = null;
        return false;
    }
}
