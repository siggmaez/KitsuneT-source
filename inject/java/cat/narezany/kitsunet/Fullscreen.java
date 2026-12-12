package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.Window;

final class Fullscreen {
    private Fullscreen() {}

    private static final String KEY = "fullscreen_on";
    private static final int WATCHING = 0x7e0c0f11;
    private static final int HIDDEN = 0x7e0c0f12;
    private static volatile Boolean cached;

    static boolean on() {
        Boolean have = cached;
        if (have != null) return have;
        Context context = Kitsune.context();
        if (context == null) return false;
        boolean value = context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false);
        cached = value;
        return value;
    }

    static void set(boolean value) {
        cached = value;
        Context context = Kitsune.context();
        if (context != null) context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply();
        Activity now = Screen.now();
        if (now != null) apply(now);
    }

    static void resumed(final Activity activity) {
        apply(activity);
        try {
            final View decor = activity.getWindow().getDecorView();
            if (decor.getTag(WATCHING) == null) {
                decor.setTag(WATCHING, Boolean.TRUE);
                decor.getViewTreeObserver().addOnWindowFocusChangeListener(focused -> {
                    if (focused) apply(activity);
                });
            }
            decor.postDelayed(() -> apply(activity), 400);
        } catch (Throwable ignored) {
        }
    }

    static void apply(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            boolean hide = on();
            View root = window.getDecorView();
            boolean ours = root.getTag(HIDDEN) != null;
            if (!hide && !ours) return;
            root.setTag(HIDDEN, hide ? Boolean.TRUE : null);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.view.WindowInsetsController control = window.getInsetsController();
                if (control == null) return;
                if (hide) {
                    control.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    control.hide(android.view.WindowInsets.Type.statusBars());
                } else {
                    control.show(android.view.WindowInsets.Type.statusBars());
                }
            } else {
                View decor = window.getDecorView();
                int flags = decor.getSystemUiVisibility();
                int wanted = hide ? flags | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        : flags & ~(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                if (wanted != flags) decor.setSystemUiVisibility(wanted);
            }
        } catch (Throwable error) {
            Diary.detail("fullscreen: " + error);
        }
    }
}
