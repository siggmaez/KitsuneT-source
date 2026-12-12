package cat.narezany.kitsunet;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.Window;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The touches of a TikTok screen, seen on their way in and never taken (2.4).
 *
 * The window's callback is wrapped once per window: every touch is shown to the parts of the mod that watch gestures
 * (the interface motion) and then goes to TikTok exactly as it came.
 */
final class TouchHook {
    private TouchHook() {}

    private static final Map<Window, Boolean> hooked = new WeakHashMap<>();

    static void hook(final Activity activity) {
        if (activity == null) return;
        final Window window = activity.getWindow();
        if (window == null) return;
        final Window.Callback base = window.getCallback();
        if (base == null) return;
        synchronized (hooked) {
            if (hooked.containsKey(window)) return;
            hooked.put(window, Boolean.TRUE);
        }
        try {
            window.setCallback((Window.Callback) Proxy.newProxyInstance(base.getClass().getClassLoader(),
                    new Class<?>[]{Window.Callback.class}, (proxy, method, args) -> {
                        if (args != null && args.length == 1 && args[0] instanceof MotionEvent
                                && method.getName().equals("dispatchTouchEvent")) {
                            try {
                                if (MusicTab.touch(activity, (MotionEvent) args[0])) return true;
                                if (PresentsTab.touch(activity, (MotionEvent) args[0])) return true;
                            } catch (Throwable error) {
                                Diary.note("music tab touch: " + error);
                            }
                            try {
                                UiMotion.touch(activity, (MotionEvent) args[0]);
                            } catch (Throwable error) {
                                Diary.note("ui motion: " + error);
                            }
                        }
                        if (args != null && args.length == 1 && args[0] instanceof android.view.KeyEvent
                                && method.getName().equals("dispatchKeyEvent")) {
                            android.view.KeyEvent key = (android.view.KeyEvent) args[0];
                            if (key.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK && MusicTab.back(activity, key)) return true;
                        }
                        try {
                            return method.invoke(base, args);
                        } catch (InvocationTargetException thrown) {
                            throw thrown.getCause();
                        }
                    }));
        } catch (Throwable error) {
            Diary.note("touch hook: " + error);
        }
    }
}
