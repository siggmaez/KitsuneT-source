package cat.narezany.kitsunet;

import android.content.Context;

final class Goodies {
    private Goodies() {}

    private static final String KEY = "goodies_on";
    private static volatile Boolean cached;

    static boolean on() {
        if (Version.LITE) return false;
        Boolean have = cached;
        if (have != null) return have;
        Context context = Kitsune.context();
        boolean value = context != null && context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true);
        if (context != null) cached = value;
        return value;
    }

    static void set(boolean value) {
        cached = value;
        Context context = Kitsune.context();
        if (context != null) context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply();
    }
}
