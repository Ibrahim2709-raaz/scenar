package com.example.scenar.ui.victim;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.CancellationSignal;
import android.os.Handler;

import androidx.core.location.LocationManagerCompat;

/** One-shot device location request with a timeout. Reports progress as user-facing messages. */
final class DeviceLocator {
    static final long TIMEOUT_MS = 12_000;

    interface Listener {
        void onLocationMessage(String message);

        void onCoordinates(VictimReportDraft.Coordinates coordinates);
    }

    private final Context context;
    private final Handler handler;
    private final Listener listener;
    private CancellationSignal request;

    DeviceLocator(Context context, Handler handler, Listener listener) {
        this.context = context;
        this.handler = handler;
        this.listener = listener;
    }

    boolean isRunning() {
        return request != null;
    }

    static boolean hasPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    void start() {
        LocationManager manager = context.getSystemService(LocationManager.class);
        if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) {
            listener.onLocationMessage("Device location is off. Turn it on or enter an address or landmark.");
            return;
        }
        boolean precise = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        String provider = precise && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
        if (!manager.isProviderEnabled(provider)) {
            listener.onLocationMessage("No location provider is available. Enter an address or landmark.");
            return;
        }
        CancellationSignal signal = new CancellationSignal();
        request = signal;
        listener.onLocationMessage("Getting device location… You can enter a location manually.");
        handler.postDelayed(() -> {
            if (request != signal) return;
            cancel();
            listener.onLocationMessage("Location timed out. You can retry or enter an address or landmark.");
        }, TIMEOUT_MS);

        try {
            LocationManagerCompat.getCurrentLocation(manager, provider, signal, handler::post, point -> {
                if (request != signal) return;
                request = null;
                if (point == null) {
                    listener.onLocationMessage("No location was received. You can retry or enter an address or landmark.");
                    return;
                }
                listener.onCoordinates(new VictimReportDraft.Coordinates(point.getLatitude(),
                        point.getLongitude(), point.hasAccuracy() ? point.getAccuracy() : null));
            });
        } catch (IllegalArgumentException | SecurityException error) {
            cancel();
            listener.onLocationMessage("Device location is unavailable. Enter an address or landmark instead.");
        }
    }

    void cancel() {
        CancellationSignal signal = request;
        request = null;
        if (signal != null) signal.cancel();
    }
}
