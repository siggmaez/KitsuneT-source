package cat.narezany.kitsunet;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * The performance mode: a switch that makes the mod, and TikTok's own effects, lighter.
 * It is on by itself on a phone that can only run 32-bit code, until the person says otherwise.
 */
public final class DevicePerformance {
    static final String KEY = "performance_mode";

    /** What TikTok is told the phone scores while the mode is on: low enough for its plain path. */
    private static final float LIGHT_SCORE = 3f;
    /** Below this much memory the live blur is left out even with the mode off. */
    private static final long SMALL_MEMORY = 4L * 1024 * 1024 * 1024;

    private static volatile Boolean chosen;
    private static volatile Boolean small;

    private DevicePerformance() {}

    static boolean light() {
        Boolean known = chosen;
        if (known != null) return known;
        SharedPreferences prefs = prefs();
        // before the app is attached there is nothing to read: answer, but do not remember
        if (prefs == null) return only32();
        boolean on = prefs.getBoolean(KEY, only32());
        chosen = on;
        return on;
    }

    static void setLight(boolean on) {
        chosen = on;
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY, on).apply();
    }

    static boolean only32() {
        String[] wide = Build.SUPPORTED_64_BIT_ABIS;
        return wide == null || wide.length == 0;
    }

    /** Whether this phone should be spared the expensive drawing. */
    static boolean limited(Context context) {
        return light() || smallMemory(context);
    }

    private static boolean smallMemory(Context context) {
        Boolean known = small;
        if (known != null) return known;
        if (context == null) return false;
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return false;
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(memory);
        boolean answer = manager.isLowRamDevice() || memory.totalMem < SMALL_MEMORY;
        small = answer;
        return answer;
    }

    /** Called by TikTok where it has just scored the device (dexpatch.py). */
    public static float score(float theirs) {
        return light() ? Math.min(theirs, LIGHT_SCORE) : theirs;
    }

    private static SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE);
    }
}
