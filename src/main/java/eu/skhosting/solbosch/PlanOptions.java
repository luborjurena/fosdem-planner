package eu.skhosting.solbosch;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.*;
import java.util.List;

final class PlanOptions {
    private final MainActivity host;
    private final SharedPreferences prefs;

    PlanOptions(MainActivity host, SharedPreferences prefs) {
        this.host = host;
        this.prefs = prefs;
    }

    void show(List<Program.Talk> plan) {
        int minutes = prefs.getInt("reminder",0);
        boolean watch = prefs.getBoolean("watch",false);
        LinearLayout form = host.column();
        form.setPadding(host.dp(18),0,host.dp(18),0);
        form.addView(host.label("Remind me before saved talks",15,host.ink,true));
        RadioGroup choices = host.intervalChoices(new int[]{0,5,10,15},minutes,false);
        form.addView(choices);
        CheckBox changes = new CheckBox(host);
        changes.setText("Notify me of time, room and cancellation changes");
        changes.setTextColor(host.ink);
        changes.setChecked(watch);
        form.addView(changes);
        form.addView(host.label("Background checks about twice daily, then every 30 minutes during FOSDEM. Android may defer checks.",13,host.muted,false));
        if (Build.VERSION.SDK_INT >= 31 && !host.getSystemService(AlarmManager.class).canScheduleExactAlarms()) {
            form.addView(host.button("Allow precise reminders ↗", () -> {
                try {
                    host.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:"+host.getPackageName())));
                } catch (ActivityNotFoundException ignored) { }
            }));
            form.addView(host.label("Without this permission Android may deliver reminders late.",13,host.muted,false));
        }
        ScrollView scroll = new ScrollView(host);
        scroll.addView(form);
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("My plan").setView(scroll)
                .setPositiveButton("Save",(dialog,which) -> {
                    int lead = MainActivity.selectedInterval(choices);
                    prefs.edit().putInt("reminder",lead).putBoolean("watch",changes.isChecked()).apply();
                    PlanAlerts.configure(host);
                    if (lead>0 || changes.isChecked()) ensurePermission();
                }).setNegativeButton("Cancel",null);
        if (!plan.isEmpty()) builder.setNeutralButton("Export ICS", (dialog,which) -> host.exportPlan());
        builder.show();
    }

    private void ensurePermission() {
        if (host.getSystemService(NotificationManager.class).areNotificationsEnabled()) return;
        if (Build.VERSION.SDK_INT >= 33) {
            host.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 17);
        } else notificationSettings();
    }

    void notificationSettings() {
        new AlertDialog.Builder(host).setTitle("Notifications are off")
                .setMessage("Allow notifications in Android settings for reminders and schedule changes.")
                .setPositiveButton("Settings",(d,w) -> host.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE,host.getPackageName())))
                .setNegativeButton("Close",null).show();
    }
}
