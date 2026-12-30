package eu.skhosting.solbosch;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import android.os.SystemClock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;
import android.webkit.WebView;

/** Owns the live overlay. No API key crosses the WebView boundary. */
final class LiveVehicles {
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ExecutorService transitWorker = Executors.newSingleThreadExecutor();
    private final VehicleFeed feed;
    private WebView map;

    LiveVehicles(MainActivity host, SharedPreferences prefs) {
        this.host = host;
        this.prefs = prefs;
        feed = new VehicleFeed(host.getAssets(),prefs);
        live = host.button(host.getString(R.string.live_vehicles),this::liveOptions);
        host.round(live,host.tint,12);
    }

    void destroy() {
        stop();
        transitWorker.shutdownNow();
    }

    private VehicleProvider selectedProvider() {
        // Keep the preference and key aliases used by existing installations.
        return prefs.getBoolean("mobilityTwin", !prefs.contains(VehicleProvider.BELGIAN_MOBILITY.keyAlias))
                ? VehicleProvider.MOBILITY_TWIN : VehicleProvider.BELGIAN_MOBILITY;
    }

    final TextView live;

    private volatile int liveGeneration;
    private final Runnable liveTick = this::loadVehicles;

    void stop() {
        liveGeneration++;
        handler.removeCallbacks(liveTick);
        if (map != null) map.evaluateJavascript("window.showVehicles?.()",null);
        map = null;
    }

    void start(WebView target) {
        stop();
        map = target;
        live.setText(R.string.live_vehicles);
        if (target == null || !new VehicleKey(prefs, selectedProvider()).exists()) return;
        if (!prefs.getBoolean("live", false)) {
            live.setText(prefs.getString("liveError", "Vehicles paused"));
            return;
        }
        live.setText(R.string.connecting);
        loadVehicles();
    }

    private void loadVehicles() {
        int generation = liveGeneration;
        VehicleProvider provider = selectedProvider();
        transitWorker.execute(() -> {
            if (generation != liveGeneration) return;
            String key;
            try {
                key = new VehicleKey(prefs, provider).read();
            } catch (Exception e) {
                liveError(generation, "Key unavailable · Edit", 0);
                return;
            }
            if (generation != liveGeneration) return;
            try {
                VehicleFeed.Snapshot snapshot = feed.load(provider, key);
                host.runOnUiThread(() -> {
                    if (generation != liveGeneration) return;
                    live.setText(host.getString(R.string.nearby, snapshot.count));
                    map.evaluateJavascript("window.showVehicles?.(" + snapshot.payload + ")", null);
                    long remaining = snapshot.refreshAt - SystemClock.elapsedRealtime();
                    handler.postDelayed(liveTick, Math.max(0, remaining));
                });
            } catch (ApiClient.HttpError e) {
                switch (e.status) {
                    case 401: liveError(generation, "Key rejected · 401", 0); break;
                    case 403: liveError(generation, "Access denied · 403", 0); break;
                    case 429: liveError(generation, "API limit · Paused", 0); break;
                    default:
                        liveError(generation, "HTTP " + e.status + " · Retrying",
                                Math.max(30, e.retrySeconds(30)));
                }
            } catch (JSONException e) {
                liveError(generation, "Invalid data · Retrying", 30);
            } catch (IOException e) {
                liveError(generation, "Offline · Retrying", 30);
            }
        });
    }

    private void liveError(int generation, String message, int retrySeconds) {
        host.runOnUiThread(() -> {
            if (generation != liveGeneration) return;
            live.setText(message);
            map.evaluateJavascript("window.showVehicles?.()", null);
            if (retrySeconds > 0) handler.postDelayed(liveTick, retrySeconds * 1000L);
            else pause(message);
        });
    }

    private void pause(String message) {
        transitWorker.execute(feed::invalidate);
        prefs.edit().putBoolean("live", false).putString("liveError", message).apply();
    }

    private void liveOptions() {
        VehicleProvider[] providers = {VehicleProvider.MOBILITY_TWIN,VehicleProvider.BELGIAN_MOBILITY};
        String[] labels = new String[providers.length];
        for (int i = 0; i < providers.length; i++) {
            VehicleProvider provider = providers[i];
            labels[i] = provider.label + (provider == VehicleProvider.MOBILITY_TWIN ? " · Recommended" : "");
            if (new VehicleKey(prefs, provider).exists()) {
                boolean running = provider == selectedProvider() && prefs.getBoolean("live", false);
                labels[i] += running ? "\nActive" : "\nSaved";
            }
        }
        new AlertDialog.Builder(host).setTitle("Live vehicles · Choose provider")
                .setItems(labels, (dialog, index) -> configure(providers[index]))
                .setNeutralButton("API usage",(d,w) -> TransitUsage.show(host,prefs))
                .setNegativeButton("Cancel", null).show();
    }

    private void configure(VehicleProvider provider) {
        VehicleKey vehicleKey = new VehicleKey(prefs, provider);
        boolean savedKey = vehicleKey.exists();
        boolean selected = provider == selectedProvider();
        boolean running = selected && prefs.getBoolean("live", false);
        LinearLayout form = host.column();
        form.setPadding(host.dp(24),host.dp(10),host.dp(24),0);
        String issue = selected ? prefs.getString("liveError","") : "";
        if (!issue.isEmpty()) {
            String hint = issue.equals("API limit · Paused") ? "Wait for the provider to reset your quota."
                    : "Check your credential and access in the " + provider.label + " portal.";
            TextView detail = host.label(issue+"\n"+hint,15,host.warning,true);
            detail.setPadding(0,0,0,host.dp(12));
            form.addView(detail);
        }
        form.addView(host.label("Estimated positions within 1 km. Each update uses one request while the map is open. Your credential is encrypted and sent only to " + provider.label + ".",15,host.ink,false));
        form.addView(host.button(provider == VehicleProvider.MOBILITY_TWIN ? "Sign in to MobilityTwin ↗" : "Belgian Mobility portal ↗",
                () -> host.open(provider.portal)));
        form.addView(host.label("Refresh every",14,host.muted,true));
        RadioGroup intervals = host.intervalChoices(new int[]{20,30,60},
                prefs.getInt("interval."+provider.name(),provider.intervalSeconds),true);
        form.addView(intervals);
        EditText input = new EditText(host);
        input.setHint(savedKey ? "Replace saved credential (optional)" : provider.inputHint);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setSingleLine();
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        form.addView(input);
        if (savedKey) form.addView(host.label("A credential is saved on this device.",13,host.muted,false));
        ScrollView scroll = new ScrollView(host);
        scroll.addView(form);
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle(provider.label)
                .setView(scroll).setPositiveButton(running ? "Update" : savedKey ? "Resume" : "Enable",null)
                .setNegativeButton("Cancel",null);
        if (running) builder.setNegativeButton("Pause",(d,w) -> {
            pause(null);
            start(map);
        });
        if (savedKey) builder.setNeutralButton(provider == VehicleProvider.MOBILITY_TWIN ? "Remove token" : "Remove key",(d,w) -> {
            vehicleKey.remove();
            if (!selected) return;
            pause(null);
            start(map);
        });
        AlertDialog dialog = builder.create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.setOnDismissListener(d -> input.getText().clear());
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = provider.normalize(input.getText().toString());
            if ((!savedKey || !value.isEmpty()) && !value.matches("[!-~]{1,256}")) {
                input.setError("Enter a single credential without spaces.");
                return;
            }
            if (!value.isEmpty()) {
                try { vehicleKey.save(value); }
                catch (Exception e) {
                    input.setError("Could not save your key securely.");
                    return;
                }
            }
            // Queue behind any in-flight call and before the next load.
            transitWorker.execute(feed::invalidate);
            prefs.edit().remove("liveError").putBoolean("mobilityTwin", provider == VehicleProvider.MOBILITY_TWIN)
                    .putInt("interval."+provider.name(),MainActivity.selectedInterval(intervals))
                    .putBoolean("live", true).apply();
            dialog.dismiss();
            start(map);
        });
    }
}
