package cat.narezany.kitsunet;

import android.content.SharedPreferences;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Playback {
    private Playback() {}

    static final String KEY_QUALITY = "play_quality", KEY_H264 = "play_h264";
    static final String[] QUALITIES = {"Авто", "Максимальное", "1080p", "720p", "540p", "Минимальное"};
    private static final int[] HEIGHTS = {0, 0, 1080, 720, 540, 0};

    private static volatile int quality = -1;
    private static volatile int h264 = -1;
    private static final Map<String, Method> methods = new ConcurrentHashMap<>();

    private static SharedPreferences prefs() {
        return AccountAppearance.prefs(Kitsune.context());
    }

    static int quality() {
        int now = quality;
        if (now < 0) {
            try {
                now = Math.max(0, Math.min(QUALITIES.length - 1, prefs().getInt(KEY_QUALITY, 0)));
            } catch (Throwable ignored) {
                now = 0;
            }
            quality = now;
        }
        return now;
    }

    static void setQuality(int value) {
        if (value < 0 || value >= QUALITIES.length) return;
        quality = value;
        prefs().edit().putInt(KEY_QUALITY, value).apply();
    }

    static boolean h264() {
        int now = h264;
        if (now < 0) {
            try {
                now = prefs().getBoolean(KEY_H264, false) ? 1 : 0;
            } catch (Throwable ignored) {
                now = 0;
            }
            h264 = now;
        }
        return now == 1;
    }

    static void setH264(boolean on) {
        h264 = on ? 1 : 0;
        prefs().edit().putBoolean(KEY_H264, on).apply();
    }

    public static List gears(List original) {
        if (original == null || original.size() < 2) return original;
        try {
            List<Object> kept = new ArrayList<Object>(original.size());
            for (Object gear : original) if (gear != null) kept.add(gear);
            if (Brightness.flat()) kept = narrow(kept, false);
            if (h264()) kept = narrow(kept, true);
            int mode = quality();
            if (mode > 0) {
                Object chosen = choose(kept, mode);
                if (chosen != null) {
                    kept = new ArrayList<Object>(1);
                    kept.add(chosen);
                }
            }
            if (kept.size() == original.size()) return original;
            HookStatus.bound("playback", "setBitRate");
            return kept;
        } catch (Throwable error) {
            HookStatus.failed("playback", "setBitRate", error);
            return original;
        }
    }

    private static List<Object> narrow(List<Object> gears, boolean codec) {
        List<Object> out = new ArrayList<Object>(gears.size());
        for (Object gear : gears) {
            boolean keep = codec ? number(gear, "getCodecType") == 0 : !hdr(gear);
            if (keep) out.add(gear);
        }
        return out.isEmpty() ? gears : out;
    }

    private static boolean hdr(Object gear) {
        Object flag = call(gear, "isHdr");
        if (Boolean.TRUE.equals(flag)) return true;
        long type = number(gear, "getHdrType");
        return type == 1 || type == 2;
    }

    private static Object choose(List<Object> gears, int mode) {
        int target = HEIGHTS[mode];
        boolean lowest = mode == QUALITIES.length - 1;
        Object best = null;
        long bestHeight = 0;
        for (Object gear : gears) {
            if (!playable(gear)) continue;
            long height = height(gear);
            if (target > 0 && height <= 0) continue;
            if (best == null || better(gear, height, best, bestHeight, target, lowest)) {
                best = gear;
                bestHeight = height;
            }
        }
        return best;
    }

    private static boolean better(Object a, long ha, Object b, long hb, int target, boolean lowest) {
        if (target > 0) {
            if ((ha <= target) != (hb <= target)) return ha <= target;
            if (ha != hb) return ha <= target ? ha > hb : ha < hb;
        }
        int compare = Long.compare(ha, hb);
        if (compare == 0) compare = Long.compare(number(a, "getFps"), number(b, "getFps"));
        if (compare == 0) compare = Long.compare(number(a, "getBitRate"), number(b, "getBitRate"));
        return lowest ? compare < 0 : compare > 0;
    }

    private static long height(Object gear) {
        long width = number(gear, "getVideoWidth"), height = number(gear, "getVideoHeight");
        if (width > 0 && height > 0) return Math.min(width, height);
        Object name = call(gear, "getGearName");
        if (name instanceof String) {
            java.util.regex.Matcher found = java.util.regex.Pattern
                    .compile("(?<![0-9])(2160|1440|1080|960|720|640|576|540|480|360|240)(?![0-9])").matcher((String) name);
            if (found.find()) return Long.parseLong(found.group(1));
        }
        return Math.max(width, height);
    }

    private static boolean playable(Object gear) {
        Object address = call(gear, "getPlayAddr");
        if (address == null) return true;
        Object urls = call(address, "getUrlList");
        return !(urls instanceof List) || !((List<?>) urls).isEmpty();
    }

    private static long number(Object target, String name) {
        Object value = call(target, name);
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }

    private static Object call(Object target, String name) {
        if (target == null) return null;
        String key = target.getClass().getName() + '#' + name;
        Method method = methods.get(key);
        try {
            if (method == null) {
                method = target.getClass().getMethod(name);
                methods.put(key, method);
            }
            return method.invoke(target);
        } catch (Throwable missing) {
            return null;
        }
    }
}
