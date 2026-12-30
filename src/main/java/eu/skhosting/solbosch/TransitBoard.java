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
    private TextView stopButton, source, showStop;
    private final TextView destinationButton, favorite;
    private String direction = "";
    private String favoriteStop, favoriteDirection;
    private String destination = "";
    private Transit.Stop earliest;
    private volatile org.json.JSONObject evenings;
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
        favoriteStop = prefs.getString("favoriteStop","");
        favoriteDirection = prefs.getString("favoriteDirection","");
        if (!favoriteStop.isEmpty()) {
            stop = Transit.Stop.valueOf(favoriteStop);
            direction = favoriteDirection;
        }
        setOrientation(VERTICAL);
        setPadding(host.dp(16), 0, host.dp(16), 0);
        setBackgroundColor(host.dark ? 0xff14111d : 0xfff7f6fb);
        stopButton = host.button("", this::chooseStop);
        host.round(stopButton, host.tint, 14);
        LinearLayout stopRow = host.row();
        stopRow.addView(stopButton,host.weight());
        showStop = host.button("Map", () -> onShowStop.accept(earliest==null ? stop : earliest));
        showStop.setCompoundDrawables(host.icon(R.drawable.ic_map,host.accent,19),null,null,null);
        showStop.setCompoundDrawablePadding(host.dp(6));
        showStop.setContentDescription("Show selected stop on map");
        favorite = host.button("☆",this::favorites);
        favorite.setTextSize(25);
        favorite.setContentDescription("Favorite stop and direction");
        favorite.setMinWidth(host.dp(48));
        stopRow.addView(favorite);
        stopRow.addView(showStop);
        addView(stopRow);
        destinationButton = host.button("Compare stops by destination  ▾",this::compare);
        addView(destinationButton);
        transitScroll = new ScrollView(host);
        departures = host.column();
        transitScroll.addView(departures);
        addView(transitScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        source = host.button("", () -> host.open("https://data.belgianmobility.io/en/data.html?agency=stibmivb"));
        source.setTextSize(12);
        addView(source);
    }

    private void favorites() {
        java.util.List<String> labels = new java.util.ArrayList<>();
        if (!favoriteStop.isEmpty()) {
            labels.add("Show " + Transit.Stop.valueOf(favoriteStop).name + (favoriteDirection.isEmpty() ? "" : " → "+favoriteDirection));
            labels.add("Remove favorite");
        }
        int offset = labels.size();
        labels.add("Save " + stop.name + " · All directions");
        java.util.Set<String> destinations = new java.util.TreeSet<>();
        if (transit != null) for (Transit.Departure d : transit.departures)
            if (d.stop==stop && !d.time.isBefore(Instant.now())) destinations.add(d.destination);
        for (String head : destinations) labels.add("Save "+stop.name+" → "+head);
        new AlertDialog.Builder(host).setTitle("Favorite stop and direction")
                .setItems(labels.toArray(new String[0]),(dialog,index) -> {
                    if (index >= offset) {
                        favoriteStop = stop.name();
                        favoriteDirection = index==offset ? "" : new java.util.ArrayList<>(destinations).get(index-offset-1);
                    } else if (index==1) {
                        favoriteStop = favoriteDirection = "";
                    }
                    prefs.edit().putString("favoriteStop",favoriteStop).putString("favoriteDirection",favoriteDirection).apply();
                    selectStop(favoriteStop.isEmpty() ? stop : Transit.Stop.valueOf(favoriteStop));
                    direction = favoriteDirection;
                    renderTransit();
                }).show();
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
        destination = "";
        direction = "";
        stop = selected;
        prefs.edit().putString("stop", stop.name()).apply();
        transitScroll.scrollTo(0, 0);
    }

    private void compare() {
        if (!direction.isEmpty()) {
            direction = "";
            renderTransit();
            return;
        }
        java.util.TreeSet<String> choices = new java.util.TreeSet<>();
        if (transit != null) {
            Instant now = Instant.now();
            for (Transit.Departure d : transit.departures)
                if (!d.time.isBefore(now)) choices.add(d.destination);
        }
        if (!destination.isEmpty()) choices.add(destination);
        java.util.List<String> names = new java.util.ArrayList<>(choices);
        names.add(0,"All destinations at " + stop.name);
        new AlertDialog.Builder(host).setTitle("Destination across all stops")
                .setSingleChoiceItems(names.toArray(new String[0]),destination.isEmpty()?0:names.indexOf(destination),
                        (dialog,index) -> {
                            dialog.dismiss();
                            destination = index==0 ? "" : names.get(index);
                            transitScroll.scrollTo(0,0);
                            renderTransit();
                        }).show();
    }

    // The map shares the board's response. Selecting markers never polls STIB.
    void shareWith(android.webkit.WebView map) {
        status.setText(loadingTransit ? host.getString(R.string.checking_departures) : host.getString(R.string.campus_location));
        if (transitError!=null) {
            Toast.makeText(host,transitError,Toast.LENGTH_SHORT).show();
        }
        if (transit == null) return;
        org.json.JSONArray rows = new org.json.JSONArray();
        for (Transit.Departure d : transit.departures) {
            rows.put(new org.json.JSONArray().put(d.stop.name()).put(d.line)
                    .put(d.destination).put(d.time.toEpochMilli()).put(d.note).put(d.point));
        }
        map.evaluateJavascript("window.showDepartures("+rows+","+transit.fetched.toEpochMilli()+")",null);
    }

    private String lastService(Transit.Departure d, Instant now) {
        if (evenings==null) return "";
        java.time.ZonedDateTime local = now.atZone(Program.BRUSSELS);
        if (local.getHour()>=4 && local.getHour()<18) return "";
        java.time.LocalDate day = local.minusHours(4).toLocalDate();
        org.json.JSONObject times = evenings.optJSONObject(day.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE));
        if (times==null) return "";
        int seconds = times.optInt(d.point+":"+d.line+":"+d.destination,-1);
        if (seconds<0) return "";
        java.time.ZonedDateTime last = day.atStartOfDay(Program.BRUSSELS).plusSeconds(seconds);
        return "Last scheduled · " + Program.TIME.format(last);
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
                TransitUsage.record(prefs,"departures");
                Transit next = ApiClient.departures();
                if (evenings==null) {
                    try {
                        evenings = new org.json.JSONObject(TextFiles.read(host.getAssets().open("last-departures.json")));
                    } catch (IOException | org.json.JSONException ignored) { }
                }
                host.runOnUiThread(() -> finishTransit(next, null, REFRESH_SECONDS));
            } catch (ApiClient.HttpError e) {
                boolean limited = e.status == 429;
                String message = limited ? "STIB request limit reached. Try again later."
                        : "Departure service returned HTTP " + e.status + ". Tap ↻ to retry.";
                int delay = e.retrySeconds(limited ? 300 : 10);
                host.runOnUiThread(() -> finishTransit(null, message, delay));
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
        else host.shareDepartures();
    }

    private void renderTransit() {
        if (!active) {
            if (loadingTransit) status.setText(host.getString(R.string.checking_departures));
            return;
        }
        earliest = null;
        showStop.setVisibility(destination.isEmpty() ? VISIBLE : INVISIBLE);
        stopButton.setText(host.getString(R.string.stop_selector,destination.isEmpty() ? stop.name : "All stops"));
        favorite.setText(stop.name().equals(favoriteStop) && direction.equals(favoriteDirection) && destination.isEmpty() ? "★" : "☆");
        destinationButton.setText(!direction.isEmpty() ? direction+"   ×" : destination.isEmpty() ? "Compare stops by destination  ▾" : "All stops → "+destination+"  ▾");
        departures.removeAllViews();
        Instant now = Instant.now();
        long age = transit == null ? 0 : Duration.between(transit.fetched, now).getSeconds();
        boolean stale = age >= 120 || age < 0;
        String updated = transit == null ? "STIB / MIVB" :
                "Updated " + Program.TIME.format(transit.fetched.atZone(Program.BRUSSELS));
        status.setText(loadingTransit ? host.getString(R.string.checking_departures) : updated + " · Brussels");
        source.setText(transit == null ? "STIB / MIVB Open Data" :
                "Source: STIB-MIVB – Open Data – " + transit.fetched.atZone(Program.BRUSSELS).toLocalDate());
        destinationButton.setVisibility(transit!=null && !stale ? VISIBLE : GONE);
        if (transitError != null) transitMessage(transitError);
        if (transit == null) return;
        if (stale) {
            if (!loadingTransit && transitError == null) transitMessage("Estimates have expired. Tap to refresh.");
            return;
        }
        int count = 0;
        java.util.Map<String,Integer> seen = new java.util.HashMap<>();

        for (Transit.Departure d : transit.departures) {
            if (d.time.isBefore(now)) continue;
            if (destination.isEmpty() ? d.stop!=stop : !d.destination.equals(destination)) continue;
            if (!direction.isEmpty() && !direction.equals(d.destination)) continue;
            String group = d.stop.name()+":"+d.line+":"+d.destination;
            int order = seen.merge(group,1,Integer::sum);
            if (order>3) continue;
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
            int color = android.graphics.Color.parseColor(host.lineColors.optString(d.line,tram ? "#5128A0" : "#006456"));
            badge.setTextColor(android.graphics.Color.luminance(color) > 0.18 ? 0xff000000 : 0xffffffff);
            host.round(badge,color,10);
            card.addView(badge);
            route.setPadding(host.dp(12),0,host.dp(6),0);
            if (destination.isEmpty()) {
                route.addView(host.label(d.service().split(" ")[0], 13, host.muted, false));
            } else {
                boolean first = count==1;
                if (first) {
                    earliest = d.stop;
                    showStop.setVisibility(VISIBLE);
                }
                route.addView(host.label(d.stop.name + (first ? " · Earliest" : ""),15,host.teal,true));
                card.setOnClickListener(v -> { selectStop(d.stop); renderTransit(); });
            }
            if (order==1) {
                String last = lastService(d,now);
                if (!last.isEmpty()) route.addView(host.label(last,13,host.warning,true));
            }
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
        if (count == 0 && !loadingTransit) transitMessage("No upcoming departures reported for this selection.");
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
