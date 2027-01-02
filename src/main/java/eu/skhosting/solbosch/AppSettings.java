package eu.skhosting.solbosch;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import java.io.IOException;

final class AppSettings {
    private static final String REPOSITORY = "https://github.com/luborjurena/fosdem-planner";
    private final MainActivity host;
    private final CampusLocation location;

    AppSettings(MainActivity host, CampusLocation location) {
        this.host = host;
        this.location = location;
    }

    void locationDenied() {
        new AlertDialog.Builder(host).setTitle(R.string.location_off)
                .setMessage(R.string.location_denied)
                .setPositiveButton("Settings", (d, w) -> host.startActivity(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + host.getPackageName()))))
                .setNegativeButton("Close", null).show();
    }

    void show() {
        LinearLayout form = host.column();
        form.setPadding(host.dp(20), host.dp(10), host.dp(20), 0);
        Switch toggle = new Switch(host);
        toggle.setText(R.string.show_location);
        toggle.setTextColor(host.ink);
        toggle.setMinHeight(host.dp(48));
        toggle.setChecked(location.enabled());
        form.addView(toggle);
        form.addView(host.label(host.getString(R.string.location_help), 14, host.muted, false));
        form.addView(host.button(host.getString(R.string.source_code), () -> host.open(REPOSITORY)));
        form.addView(host.button(host.getString(R.string.report_issue), () -> host.open(REPOSITORY + "/issues")));
        form.addView(host.button(host.getString(R.string.about_sources), this::about));

        ScrollView scroll = new ScrollView(host);
        scroll.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle(R.string.settings_info).setView(scroll)
                .setPositiveButton("Close", null).show();
        toggle.setOnCheckedChangeListener((view, checked) -> {
            dialog.dismiss();
            location.setEnabled(checked);
        });
    }

    private void about() {
        new AlertDialog.Builder(host).setTitle("FOSDEM 2027 Planner")
                .setMessage("Unofficial planner by skHosting.eu\n\nSchedule, speaker names and campus outlines from fosdem.org · CC BY 4.0. Adapted for this app.\n\nMap and walking estimates © OpenStreetMap contributors · ODbL 1.0 · Leaflet 1.9.4. Entrance details from ULB Solbosch and OpenStreetMap. Building H levels and the approximate H2 doorway use historical FOSDEM plans. Check signs for open doors. Walking times are estimates to the nearest mapped entrance and exclude indoor routes.\n\nStops and estimated arrivals adapted from STIB-MIVB Open Data · CC BY 4.0."
                        + "\n\nDepartures use the public Belgian Mobility API without an API key. "
                        + "The provider lists limits of 10 requests per minute and 100 per day. "
                        + "If a limit is reached, departure updates may be temporarily unavailable. "
                        + "Switching stops uses the same data and sends no extra requests.\n\nLive vehicles use your own MobilityTwin Brussels token (recommended) or Belgian Mobility key. Choose a 20, 30 or 60 second interval. MobilityTwin also reports delays when available. Positions are estimates based on STIB-MIVB routes (21 Dec 2026). B and T symbols by STIB-MIVB via Wikimedia Commons.")
                .setPositiveButton("Privacy policy",(d,w) -> host.open("https://gist.github.com/luborjurena/487eb330a1dbc2a05172f37e9c1bd3c6"))
                .setNeutralButton("Sources",(d,w) -> host.open(Program.BASE+"events/"))
                .setNegativeButton("Leaflet license",(d,w) -> {
                    try {
                        new AlertDialog.Builder(host).setMessage(TextFiles.read(host.getAssets().open("leaflet-license")))
                                .setPositiveButton("Close",null).show();
                    } catch (IOException ignored) {}
                }).show();
    }
}
