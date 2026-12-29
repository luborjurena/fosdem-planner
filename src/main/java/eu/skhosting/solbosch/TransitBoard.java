package eu.skhosting.solbosch;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

final class TransitBoard extends LinearLayout {
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final TextView status;
    private boolean active;
    private static final int REFRESH_SECONDS = 30;
    private final ExecutorService transitWorker = Executors.newSingleThreadExecutor();
    private Transit transit;
    private Transit.Stop stop;
    private LinearLayout departures;
    private ScrollView transitScroll;
    private TextView stopButton, source;
    private boolean loadingTransit;
    private long retryAt;
    private String transitError;

    private final Runnable transitTick = new Runnable() {
        @Override public void run() {
            if (!active) return;
            renderTransit();
            postDelayed(this, 15000);
        }
    };

    void start() {
        active = true;
        removeCallbacks(transitTick);
        refreshTransit(false);
        postDelayed(transitTick, 15000);
    }

    void stopUpdates() {
        active = false;
        removeCallbacks(transitTick);
    }

    void destroy() {
        stopUpdates();
        transitWorker.shutdownNow();
    }

    TransitBoard(MainActivity host, SharedPreferences prefs, TextView status,
                 java.util.function.Consumer<Transit.Stop> onShowStop) {
        super(host);
        this.host = host;
        this.prefs = prefs;
        this.status = status;
        stop = Transit.Stop.valueOf(prefs.getString("stop","ULB"));
        setOrientation(VERTICAL);
        setPadding(host.dp(16), 0, host.dp(16), 0);
        setBackgroundColor(host.dark ? 0xff14111d : 0xfff7f6fb);
        stopButton = host.button("", this::chooseStop);
        host.round(stopButton, host.tint, 14);
        LinearLayout stopRow = host.row();
        stopRow.addView(stopButton,host.weight());
        TextView showStop = host.button("Map", () -> onShowStop.accept(stop));
        showStop.setCompoundDrawables(host.icon(R.drawable.ic_map,host.accent,19),null,null,null);
        showStop.setCompoundDrawablePadding(host.dp(6));
        showStop.setContentDescription("Show selected stop on map");
        stopRow.addView(showStop);
        addView(stopRow);
        transitScroll = new ScrollView(host);
        departures = host.column();
        transitScroll.addView(departures);
        addView(transitScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        source = host.button("", () -> host.open("https://data.belgianmobility.io/en/data.html?agency=stibmivb"));
        source.setTextSize(12);
        addView(source);
    }

    private void chooseStop() {
        Transit.Stop[] stops = Transit.Stop.values();
        String[] names = new String[stops.length];
        for (int i = 0; i < names.length; i++) names[i] = stops[i].name;
        new AlertDialog.Builder(host).setTitle("Stops near Solbosch")
                .setSingleChoiceItems(names, stop.ordinal(), (dialog, index) -> {
                    dialog.dismiss();
                    selectStop(stops[index]);
                    renderTransit();
                }).show();
    }

    void selectStop(Transit.Stop selected) {
        stop = selected;
        prefs.edit().putString("stop", stop.name()).apply();
        transitScroll.scrollTo(0, 0);
    }

    void refreshTransit(boolean manual) {
        if (loadingTransit) { renderTransit(); return; }
        long remaining = retryAt - SystemClock.elapsedRealtime();
        if (remaining > 0) {
            if (manual) Toast.makeText(host, "Refresh in " + ((remaining + 999) / 1000) + " s",
                    Toast.LENGTH_SHORT).show();
            renderTransit();
            return;
        }
        loadingTransit = true;
        transitError = null;
        renderTransit();
        transitWorker.execute(() -> {
            try {
                Transit next = Transit.fetch();
                host.runOnUiThread(() -> finishTransit(next, null, REFRESH_SECONDS));
            } catch (Transit.RateLimitException e) {
                host.runOnUiThread(() -> finishTransit(null, "STIB request limit reached. Try again later.", 300));
            } catch (IOException | org.json.JSONException e) {
                host.runOnUiThread(() -> finishTransit(null, "Could not load departures. Tap ↻ to retry.", 10));
            }
        });
    }

    private void finishTransit(Transit next, String error, int cooldown) {
        if (host.isDestroyed()) return;
        loadingTransit = false;
        retryAt = SystemClock.elapsedRealtime() + cooldown * 1000L;
        transitError = error;
        if (next != null) transit = next;
        if (active) renderTransit();
    }

    private void renderTransit() {
        stopButton.setText(host.getString(R.string.stop_selector,stop.name));
        departures.removeAllViews();
        Instant now = Instant.now();
        long age = transit == null ? 0 : Duration.between(transit.fetched, now).getSeconds();
        boolean stale = age >= 120 || age < 0;
        String updated = transit == null ? "STIB / MIVB" :
                "Updated " + Program.TIME.format(transit.fetched.atZone(Program.BRUSSELS));
        status.setText(loadingTransit ? "Checking departures…" : updated + " · Brussels");
        source.setText(transit == null ? "STIB / MIVB Open Data" :
                "Source: STIB-MIVB – Open Data – " + transit.fetched.atZone(Program.BRUSSELS).toLocalDate());
        if (transitError != null) transitMessage(transitError);
        if (transit == null) return;
        if (stale) {
            if (!loadingTransit && transitError == null) transitMessage("Estimates have expired. Tap to refresh.");
            return;
        }
        int count = 0;
        for (Transit.Departure d : transit.departures) {
            if (d.stop != stop || d.time.isBefore(now)) continue;
            count++;
            LinearLayout card = host.row();
            host.round(card, host.surface, 14);
            card.setPadding(host.dp(12), host.dp(10), host.dp(14), host.dp(10));
            LinearLayout route = host.column();
            TextView badge = host.label(d.line,17,host.surface,true);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(host.dp(46));
            badge.setMinHeight(host.dp(38));
            badge.setPadding(host.dp(6),0,host.dp(6),0);
            boolean tram = d.service().startsWith("Tram");
            host.round(badge,tram ? host.accent : host.teal,10);
            card.addView(badge);
            route.setPadding(host.dp(12),0,host.dp(6),0);
            route.addView(host.label(d.service().split(" ")[0], 13, host.muted, false));
            route.addView(host.label(d.destination, 16, host.ink, true));
            if (!d.note.isEmpty()) route.addView(host.label(d.note, 13, host.muted, false));
            card.addView(route, host.weight());
            LinearLayout timing = host.column();
            long seconds = Duration.between(now, d.time).getSeconds();
            TextView wait = host.label(seconds < 60 ? "<1 min" : (seconds + 59) / 60 + " min", 17, host.accent, true);
            wait.setGravity(Gravity.END);
            timing.addView(wait);
            TextView time = host.label(Program.TIME.format(d.time.atZone(Program.BRUSSELS)), 14, host.muted, false);
            time.setGravity(Gravity.END);
            timing.addView(time);
            card.addView(timing);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = host.dp(8);
            departures.addView(card, params);
        }
        if (count == 0 && !loadingTransit) transitMessage("No upcoming departures reported for this stop.");
    }

    private void transitMessage(String message) {
        TextView text = host.label(message, 16, host.muted, false);
        text.setPadding(host.dp(8), host.dp(20), host.dp(8), host.dp(16));
        text.setOnClickListener(v -> refreshTransit(true));
        text.setGravity(Gravity.CENTER);
        text.setMinHeight(host.dp(56));
        host.round(text,host.tint,12);
        departures.addView(text);
    }
}
