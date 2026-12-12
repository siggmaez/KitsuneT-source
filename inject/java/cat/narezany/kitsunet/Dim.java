package cat.narezany.kitsunet;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Against burn-in: everything drawn over a playing video is made fainter. Found from the video
 * itself: climbing from its surface up to the screen's size, whatever stands beside the way up is
 * drawn over the video (or under it, where dimming changes nothing).
 */
public final class Dim {

    public static final String KEY_ON = "dim_on", KEY_HOW = "dim_how";
    private static final String KEY_SEEN = "dim_shown";
    public static final int DEFAULT = 35;

    /** Each dimmed view and the alpha TikTok gave it. */
    private static final WeakHashMap<View, Float> dimmed = new WeakHashMap<>();
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static WeakReference<Activity> screen = new WeakReference<>(null);
    private static boolean writing;
    private static final Runnable again = new Runnable() {
        @Override public void run() {
            Activity activity = screen.get();
            if (activity == null || !isConfigured()) return;
            applyNow(activity);
            handler.postDelayed(this, 500);
        }
    };

    private Dim() {}

    private static android.content.SharedPreferences prefs() {
        return AccountAppearance.prefs(Kitsune.context());
    }

    static void reloadSettings() {
        retry();
    }

    /** Whether the feature is there at all (the settings switch). */
    public static boolean isConfigured() {
        try { return prefs().getBoolean(KEY_ON, false); } catch (Throwable ignored) { return false; }
    }

    /** Whether it dims right now: the eye on the screen can look through it for a while. */
    public static boolean isEnabled() {
        try { return isConfigured() && !prefs().getBoolean(KEY_SEEN, false); } catch (Throwable ignored) { return false; }
    }

    public static void setEnabled(boolean on) {
        prefs().edit().putBoolean(KEY_ON, on).putBoolean(KEY_SEEN, false).apply();
        retry();
    }

    static void toggleOpacity() {
        prefs().edit().putBoolean(KEY_SEEN, isEnabled()).apply();
        retry();
    }

    public static int strength() {
        try { return Math.max(0, Math.min(100, prefs().getInt(KEY_HOW, DEFAULT))); } catch (Throwable ignored) { return DEFAULT; }
    }

    public static void setStrength(int strength) {
        prefs().edit().putInt(KEY_HOW, strength).apply();
        retry();
    }

    private static float factor() {
        return Math.max(.08f, 1f - strength() / 100f);
    }

    public static void watch(Activity activity) {
        if (creationActivity(activity.getClass().getName().toLowerCase(java.util.Locale.ROOT))) return;
        screen = new WeakReference<>(activity);
        retry();
    }

    public static void apply(Activity activity) {
        watch(activity);
    }

    static void retry() {
        handler.removeCallbacks(again);
        if (!isEnabled()) restore();
        if (isConfigured()) handler.post(again);
    }

    /** The camera and the editor keep their own buttons as they are. */
    static boolean creationActivity(String name) {
        return name.contains("record") || name.contains("camera") || name.contains("shoot")
                || name.contains("edit") || name.contains("publish");
    }

    public static void applyNow(Activity activity) {
        try {
            if (!isEnabled()) { restore(); return; }
            View decor = activity.getWindow().getDecorView();
            ArrayList<View> videos = new ArrayList<>();
            videos(decor, videos, 0);
            if (videos.isEmpty() || panelOpen(decor)) { restore(); return; }
            for (View video : videos) {
                View way = video;
                while (way.getParent() instanceof ViewGroup && way != decor) {
                    ViewGroup parent = (ViewGroup) way.getParent();
                    for (int i = 0; i < parent.getChildCount(); i++) {
                        View beside = parent.getChildAt(i);
                        if (beside != way && !hasVideo(beside, 0)) fade(beside);
                    }
                    // the page of the feed is as far as it goes: above it are the other pages
                    if (parent.getClass().getName().contains("ViewPager")) break;
                    way = parent;
                }
            }
        } catch (Throwable error) {
            Diary.note("dim: " + error);
        }
    }

    private static void videos(View view, ArrayList<View> found, int level) {
        if (view.getVisibility() != View.VISIBLE || level > 40) return;
        if (isVideo(view)) {
            if (view.getHeight() > view.getResources().getDisplayMetrics().heightPixels / 3) found.add(view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) videos(group.getChildAt(i), found, level + 1);
        }
    }

    private static boolean isVideo(View view) {
        return view instanceof TextureView || view instanceof SurfaceView;
    }

    private static boolean hasVideo(View view, int level) {
        if (isVideo(view)) return true;
        if (!(view instanceof ViewGroup) || level > 20) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) if (hasVideo(group.getChildAt(i), level + 1)) return true;
        return false;
    }

    private static void fade(View view) {
        if (!dimmed.containsKey(view)) {
            dimmed.put(view, view.getAlpha());
            write(view, view.getAlpha() * factor());
        } else {
            float wanted = dimmed.get(view) * factor();
            if (Math.abs(view.getAlpha() - wanted) > .01f) write(view, wanted);
        }
    }

    private static void write(View view, float alpha) {
        writing = true;
        try { view.setAlpha(alpha); } finally { writing = false; }
    }

    private static void restore() {
        for (java.util.Map.Entry<View, Float> one : new ArrayList<>(dimmed.entrySet()))
            if (one.getKey() != null) write(one.getKey(), one.getValue());
        dimmed.clear();
    }

    /** Comments or another sheet over the lower part of the screen. */
    static boolean panelOpen(View root) {
        return panel(root, root.getHeight(), 0);
    }

    static boolean panelContent(View view) {
        String name = view.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        return name.contains("comment") && (name.contains("list") || name.contains("recycler") || name.contains("panel"));
    }

    private static boolean panel(View view, int screenHeight, int level) {
        if (view.getVisibility() != View.VISIBLE || level > 40) return false;
        if (panelContent(view) && view.getHeight() > screenHeight / 4) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                if (panel(group.getChildAt(i), screenHeight, level + 1)) return true;
        }
        return false;
    }

    /** TikTok sets an alpha of its own on a dimmed view: it stays fainter by the same measure. */
    public static float alphaFor(View view, float alpha) {
        if (writing || !dimmed.containsKey(view)) return alpha;
        dimmed.put(view, alpha);
        return alpha * factor();
    }

    static float undimmed(View view) {
        Float own = dimmed.get(view);
        return own == null ? view.getAlpha() : own;
    }
}
