package ru.school.espdcert;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Build;
import android.provider.Settings;

import java.net.Inet4Address;
import java.net.InetAddress;

/** Чтение и изменение системных переключателей разработчика и ADB. */
final class DevTools {

    static final String WIRELESS_ADB_KEY = "adb_wifi_enabled";
    static final String ACTION_WIRELESS_DEBUGGING = "android.settings.WIRELESS_DEBUGGING_SETTINGS";

    private DevTools() {
    }

    static boolean isDeveloperMode(Context c) {
        return getGlobalInt(c, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) != 0;
    }

    static boolean isAdbEnabled(Context c) {
        return getGlobalInt(c, Settings.Global.ADB_ENABLED) != 0;
    }

    static boolean isWirelessAdbEnabled(Context c) {
        if (Build.VERSION.SDK_INT < 30) return false;
        return getGlobalInt(c, WIRELESS_ADB_KEY) != 0;
    }

    private static int getGlobalInt(Context c, String key) {
        try {
            return Settings.Global.getInt(c.getContentResolver(), key, 0);
        } catch (Exception e) {
            return 0;
        }
    }

    static boolean canWriteSecureSettings(Context c) {
        try {
            return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    /** Пытается записать глобальную настройку и проверяет, что значение изменилось. */
    static boolean setGlobalFlag(Context c, String key, boolean enabled) {
        try {
            Settings.Global.putInt(c.getContentResolver(), key, enabled ? 1 : 0);
            return getGlobalInt(c, key) == (enabled ? 1 : 0);
        } catch (Exception e) {
            return false;
        }
    }

    /** IPv4-адрес активного подключения (Wi-Fi или Ethernet), либо null. */
    static String getIpv4Address(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return null;
            Network n = cm.getActiveNetwork();
            if (n == null) return null;
            LinkProperties lp = cm.getLinkProperties(n);
            if (lp == null) return null;
            for (LinkAddress la : lp.getLinkAddresses()) {
                InetAddress a = la.getAddress();
                if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                    return a.getHostAddress();
                }
            }
        } catch (Exception e) {
            // нет сети или нет прав
        }
        return null;
    }
}
