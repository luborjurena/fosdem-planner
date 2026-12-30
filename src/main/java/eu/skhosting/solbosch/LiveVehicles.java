package eu.skhosting.solbosch;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.concurrent.*;
import android.webkit.WebView;

/** Owns the live overlay. No API key crosses the WebView boundary. */
final class LiveVehicles {
    private final MainActivity host;
    private final SharedPreferences prefs;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ExecutorService transitWorker = Executors.newSingleThreadExecutor();
    private WebView map;

    LiveVehicles(MainActivity host, SharedPreferences prefs) {
        this.host = host;
        this.prefs = prefs;
        vehicleKey = new VehicleKey(prefs);
        live = host.button(host.getString(R.string.live_vehicles),this::liveOptions);
        host.round(live,host.tint,12);
    }

    void destroy() {
        stop();
        transitWorker.shutdownNow();
    }

    private final Vehicles vehicles = new Vehicles();
    private final VehicleKey vehicleKey;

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
        if (vehicleKey.exists() && !prefs.getBoolean("live",false))
            live.setText(prefs.getString("liveError","Vehicles paused"));
        if (vehicleKey.exists() && prefs.getBoolean("live",false)) {
            live.setText(R.string.connecting);
            if (map != null) loadVehicles();
        }
    }

    private void loadVehicles() {
        int generation = liveGeneration;
        transitWorker.execute(() -> {
            if (generation != liveGeneration) return;
            String key;
            try { key = vehicleKey.read(); }
            catch (Exception e) {
                liveError(generation,"Key unavailable · Edit",0);
                return;
            }
            try {
                org.json.JSONObject data = vehicles.fetch(host.getApplicationContext(), key);
                int count = data.getJSONArray("points").length();
                host.runOnUiThread(() -> {
                    if (generation != liveGeneration) return;
                    live.setText(host.getString(R.string.nearby,count));
                    map.evaluateJavascript("window.showVehicles?.("+data+",'"+java.time.ZonedDateTime.now(Program.BRUSSELS).toLocalDate()+"')",null);
                    handler.postDelayed(liveTick,15000);
                });
            } catch (Vehicles.Rejected e) {
                liveError(generation,e.status==401 ? "Key rejected · 401" : "Access denied · 403",0);
            } catch (Transit.RateLimitException e) {
                liveError(generation,"API limit · Paused",0);
            } catch (Exception e) {
                liveError(generation,"Offline · Retrying",30000);
            }
        });
    }

    private void liveError(int generation, String message, int retry) {
        host.runOnUiThread(() -> {
            if (generation != liveGeneration) return;
            live.setText(message);
            map.evaluateJavascript("window.showVehicles?.()",null);
            if (retry>0) handler.postDelayed(liveTick,retry);
            else prefs.edit().putBoolean("live",false).putString("liveError",message).apply();
        });
    }

    private void liveOptions() {
        boolean savedKey = vehicleKey.exists();
        boolean running = prefs.getBoolean("live",false);
        LinearLayout form = host.column();
        form.setPadding(host.dp(24),host.dp(10),host.dp(24),0);
        String issue = prefs.getString("liveError","");
        if (!issue.isEmpty()) {
            String hint = issue.contains("401") ? "Check your key and subscription in the developer portal."
                    : issue.contains("403") ? "Check that VehiclePositions is included in your subscription."
                    : issue.contains("limit") ? "Wait for the provider to reset your quota."
                    : "Enter a new key or remove the saved key.";
            TextView detail = host.label(issue+"\n"+hint,15,host.warning,true);
            detail.setPadding(0,0,0,host.dp(12));
            form.addView(detail);
        }
        form.addView(host.label("Estimated positions within 1 km of Solbosch. Arrows show travel direction. The map checks STIB-MIVB every 15 seconds while open. Each update uses one request from your quota.",15,host.ink,false));
        form.addView(host.button("Belgian Mobility API ↗", () -> host.open("https://data.belgianmobility.io/en/knowledge-base.html")));
        form.addView(host.label("Use either key for VehiclePositions. Your key is encrypted on this device and sent only to Belgian Mobility.",14,host.muted,false));
        EditText input = new EditText(host);
        input.setHint(savedKey ? "Replace saved key (optional)" : "Primary or secondary key");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setSingleLine();
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        form.addView(input);
        if (savedKey) form.addView(host.label("A key is saved on this device.",13,host.muted,false));
        ScrollView scroll = new ScrollView(host);
        scroll.addView(form);
        AlertDialog.Builder builder = new AlertDialog.Builder(host).setTitle("Live vehicles")
                .setView(scroll).setPositiveButton(running ? "Update" : savedKey ? "Resume" : "Enable",null)
                .setNegativeButton("Cancel",null);
        if (running) builder.setNegativeButton("Pause",(d,w) -> {
            prefs.edit().remove("liveError").putBoolean("live",false).apply();
            start(map);
        });
        if (savedKey) builder.setNeutralButton("Remove key",(d,w) -> {
            vehicleKey.remove();
            prefs.edit().remove("liveError").putBoolean("live",false).apply();
            start(map);
        });
        AlertDialog dialog = builder.create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.setOnDismissListener(d -> input.getText().clear());
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString().trim();
            if ((!savedKey || !value.isEmpty()) && !value.matches("[!-~]{1,256}")) {
                input.setError("Enter one API key without spaces.");
                return;
            }
            if (!value.isEmpty()) {
                try { vehicleKey.save(value); }
                catch (Exception e) {
                    input.setError("Could not save your key securely.");
                    return;
                }
            }
            prefs.edit().remove("liveError").putBoolean("live",true).apply();
            dialog.dismiss();
            start(map);
        });
    }
}
