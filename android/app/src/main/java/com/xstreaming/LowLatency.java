package com.xstreaming;

import android.app.Activity;
import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.view.InputDevice;

/** What Android offers to cut the delay between gamepad and picture, held while the player is on screen. */
@SuppressWarnings("deprecation")
final class LowLatency {
    private final Activity activity;
    private final WifiManager.WifiLock[] locks;

    LowLatency(Activity activity) {
        this.activity = activity;
        WifiManager wifi = (WifiManager) activity.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        // Some chips ignore the low-latency lock: the older one still keeps them from dozing between packets.
        int[] modes = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? new int[] {WifiManager.WIFI_MODE_FULL_LOW_LATENCY, WifiManager.WIFI_MODE_FULL_HIGH_PERF}
                : new int[] {WifiManager.WIFI_MODE_FULL_HIGH_PERF};
        locks = new WifiManager.WifiLock[modes.length];
        for (int i = 0; i < modes.length; i++) {
            locks[i] = wifi.createWifiLock(modes[i], "conclaude:" + modes[i]);
            locks[i].setReferenceCounted(false);
        }
    }

    void start() {
        for (WifiManager.WifiLock lock : locks) {
            try {
                lock.acquire();
            } catch (RuntimeException ignored) {
                // Playing works without it, only less promptly.
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Asks the TV for its game mode over HDMI (ALLM).
            activity.getWindow().setPreferMinimalPostProcessing(true);
            // Sticks and triggers reach the app at once instead of waiting for the next screen refresh.
            activity.getWindow().getDecorView().requestUnbufferedDispatch(InputDevice.SOURCE_CLASS_JOYSTICK);
        }
    }

    void stop() {
        for (WifiManager.WifiLock lock : locks) {
            if (lock.isHeld()) {
                lock.release();
            }
        }
    }
}
