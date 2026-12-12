package cat.narezany.kitsunet;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Which screens of the app are on: one set of lifecycle callbacks for those who need to know. */
final class Visits implements Application.ActivityLifecycleCallbacks {

    private static boolean registered, drawn;
    private static int started;
    private static final java.util.ArrayList<Runnable> waiting = new java.util.ArrayList<>();

    static synchronized void start(Application application) {
        if (registered) return;
        registered = true;
        application.registerActivityLifecycleCallbacks(new Visits());
    }

    /** Work that may wait until something is on the screen. */
    static synchronized void afterFirstFrame(Runnable work) {
        if (drawn) new Handler(Looper.getMainLooper()).post(work);
        else waiting.add(work);
    }

    static boolean visible() {
        return started > 0;
    }

    private static synchronized void shown(Activity activity) {
        if (drawn) return;
        activity.getWindow().getDecorView().post(() -> {
            synchronized (Visits.class) {
                drawn = true;
                Handler handler = new Handler(Looper.getMainLooper());
                for (Runnable work : waiting) handler.post(work);
                waiting.clear();
            }
        });
    }

    @Override public void onActivityCreated(Activity activity, Bundle state) {}
    @Override public void onActivityStarted(Activity activity) {
        started++;
        BeatHaptics.update();
    }
    @Override public void onActivityResumed(Activity activity) {
        try {
            shown(activity);
            BeatHaptics.screen(activity);
        } catch (Throwable ignored) {}
    }
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {
        if (started > 0) started--;
        BeatHaptics.update();
    }
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
