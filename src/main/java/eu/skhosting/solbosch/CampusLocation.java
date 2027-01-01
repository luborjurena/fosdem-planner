package eu.skhosting.solbosch;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.concurrent.TimeUnit;

/** Subscribes only while the user has enabled location and the campus map is visible. */
final class CampusLocation implements LocationListener {
    interface Display {
        void showPosition(Location fix, String status, boolean centre);
    }

    static final int REQUEST = 43;
    private static final String ENABLED = "campusLocation";
    private static final long UPDATE_MS = 5_000;
    private static final long MAX_AGE_MS = 60_000;
    private static final long PREFER_PRECISE_NS = TimeUnit.SECONDS.toNanos(20);

    private final Activity host;
    private final SharedPreferences prefs;
    private final Display display;
    private final LocationManager manager;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable expire = () -> clear(R.string.location_waiting);
    private boolean visible;
    private boolean listening;
    private boolean centre;
    private Location last;

    CampusLocation(Activity host, SharedPreferences prefs, Display display) {
        this.host = host;
        this.prefs = prefs;
        this.display = display;
        manager = host.getSystemService(LocationManager.class);
    }

    boolean enabled() {
        return prefs.getBoolean(ENABLED, false);
    }

    private boolean granted(String permission) {
        return host.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(ENABLED, enabled).apply();
        centre = enabled;
        if (enabled && !granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            host.requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST);
        } else {
            refresh();
        }
    }

    boolean permissionResult() {
        if (!granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            setEnabled(false);
            return false;
        }
        refresh();
        return true;
    }

    void locate() {
        if (enabled() && !listening && granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            host.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        } else {
            setEnabled(true);
        }
    }

    void setVisible(boolean visible) {
        if (this.visible == visible) return;
        this.visible = visible;
        refresh();
    }

    private void refresh() {
        if (listening) {
            listening = false;
            manager.removeUpdates(this);
        }
        if (!visible || !enabled()) {
            clear(0);
            return;
        }
        if (!granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            clear(R.string.location_permission_required);
            return;
        }

        clear(R.string.location_waiting);
        subscribe(LocationManager.NETWORK_PROVIDER);
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) subscribe(LocationManager.GPS_PROVIDER);
        if (!listening) clear(R.string.location_unavailable);
    }

    private void subscribe(String provider) {
        try {
            if (!manager.isProviderEnabled(provider)) return;
            manager.requestLocationUpdates(provider, UPDATE_MS, 0, this);
            listening = true;
            Location cached = manager.getLastKnownLocation(provider);
            if (cached != null) onLocationChanged(cached);
        } catch (SecurityException | IllegalArgumentException ignored) {
            // Provider access can change between the check and registration.
        }
    }

    private void clear(int message) {
        timer.removeCallbacks(expire);
        last = null;
        display.showPosition(null, message == 0 ? "" : host.getString(message), false);
    }

    private boolean accepts(Location fix) {
        if (!fix.hasAccuracy() || !Float.isFinite(fix.getAccuracy()) || fix.getAccuracy() < 0
                || !Double.isFinite(fix.getLatitude()) || !Double.isFinite(fix.getLongitude())) return false;
        if (last == null) return true;
        // A newer but much coarser network fix should not displace a recent GPS fix.
        long delta = fix.getElapsedRealtimeNanos() - last.getElapsedRealtimeNanos();
        return delta > 0 && (delta >= PREFER_PRECISE_NS || fix.getAccuracy() <= last.getAccuracy() * 2);
    }

    @Override public void onLocationChanged(Location fix) {
        if (!listening || !accepts(fix)) return;
        long age = TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - fix.getElapsedRealtimeNanos());
        if (age < 0 || age >= MAX_AGE_MS) return;
        last = fix;
        timer.removeCallbacks(expire);
        timer.postDelayed(expire, MAX_AGE_MS - age);
        display.showPosition(fix, "", centre);
        if (fix.getAccuracy() <= 80) centre = false;
    }

    @Override public void onProviderDisabled(String provider) {
        if (listening) refresh();
    }

    @Override public void onProviderEnabled(String provider) {}
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
}
