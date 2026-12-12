package cat.narezany.kitsunet;

import android.app.Activity;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import java.lang.ref.WeakReference;

/** How one video gives way to the next: the pages of the feed's pager are shaped as they move. */
final class FeedScroll {

    static final String KEY = "feed_scroll_effect", KEY_STRENGTH = "feed_scroll_strength",
            KEY_DEPTH = "feed_scroll_depth", KEY_BLUR = "feed_scroll_blur";
    static final int NONE = 0, CUBE = 1, DEPTH = 2, STACK = 3, ZOOM = 4, TILT = 5, FADE = 6;
    static final String[] NAMES = {"Обычная", "Куб", "Вглубь", "Стопка", "Приближение", "Наклон", "Растворение"};

    private static WeakReference<ViewGroup> pager = new WeakReference<>(null);
    private static final java.util.WeakHashMap<View, Boolean> watched = new java.util.WeakHashMap<>();
    private static long looked;

    private FeedScroll() {}

    private static int number(String key, int fallback) {
        try {
            return AccountAppearance.prefs(Kitsune.context()).getInt(key, fallback);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static boolean flag(String key) {
        try {
            return AccountAppearance.prefs(Kitsune.context()).getBoolean(key, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static int effect() {
        int effect = number(KEY, NONE);
        return effect < NONE || effect > FADE ? NONE : effect;
    }

    static int strength() {
        return Math.max(0, Math.min(100, number(KEY_STRENGTH, 60)));
    }

    static void set(int effect) {
        AccountAppearance.prefs(Kitsune.context()).edit().putInt(KEY, effect).apply();
        refresh();
    }

    static void setStrength(int strength) {
        AccountAppearance.prefs(Kitsune.context()).edit().putInt(KEY_STRENGTH, strength).apply();
        refresh();
    }

    static String name() {
        return Local.of(NAMES[effect()]);
    }

    static boolean depth() {
        return flag(KEY_DEPTH);
    }

    static boolean blur() {
        return flag(KEY_BLUR);
    }

    static void setDepth(boolean on) {
        AccountAppearance.prefs(Kitsune.context()).edit().putBoolean(KEY_DEPTH, on).apply();
        refresh();
    }

    static void setBlur(boolean on) {
        AccountAppearance.prefs(Kitsune.context()).edit().putBoolean(KEY_BLUR, on).apply();
        refresh();
    }

    private static boolean wanted() {
        return effect() != NONE || depth() || blur();
    }

    static void attach(Activity activity) {
        final View decor = activity.getWindow().getDecorView();
        if (watched.put(decor, true) != null) return;
        decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                try {
                    if (wanted()) frame(decor);
                } catch (Throwable ignored) {}
                return true;
            }
        });
    }

    static void check() {
        pager = new WeakReference<>(null);
    }

    static void refresh() {
        ViewGroup found = pager.get();
        if (found == null) return;
        for (int i = 0; i < found.getChildCount(); i++) transform(found.getChildAt(i), 0f);
        found.invalidate();
    }

    private static void frame(View decor) {
        ViewGroup found = pager.get();
        if (found == null || !found.isAttachedToWindow() || !found.isShown()) {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - looked < 700) return;
            looked = now;
            found = search(decor, decor.getHeight(), 0);
            if (found == null) return;
            pager = new WeakReference<>(found);
        }
        if (found.getHeight() <= 0) return;
        for (int i = 0; i < found.getChildCount(); i++) {
            View page = found.getChildAt(i);
            transform(page, (page.getTop() - found.getScrollY()) / (float) found.getHeight());
        }
    }

    /** A tall pager whose pages are one under another. */
    private static ViewGroup search(View view, int screen, int level) {
        if (!(view instanceof ViewGroup) || level > 30 || !view.isShown()) return null;
        ViewGroup group = (ViewGroup) view;
        if (group.getHeight() > screen * .7f && isPager(group.getClass())) return group;
        for (int i = 0; i < group.getChildCount(); i++) {
            ViewGroup found = search(group.getChildAt(i), screen, level + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static boolean isPager(Class<?> type) {
        for (; type != null; type = type.getSuperclass()) {
            if (type.getName().contains("VerticalViewPager")) return true;
        }
        return false;
    }

    /** offset: 0 is the page on the screen, 1 the one right under it, -1 right above. */
    static void transform(View page, float offset) {
        float at = Math.max(-1f, Math.min(1f, offset));
        float far = Math.abs(at), power = strength() / 100f;
        float scale = 1f, alpha = 1f, turnX = 0f, turn = 0f, shift = 0f;
        float height = page.getHeight();
        switch (effect()) {
            case CUBE: turnX = -60f * at * power; break;
            case DEPTH: if (at > 0) { scale = 1 - .3f * far * power; alpha = 1 - far * power; shift = -at * height * power; } break;
            case STACK: if (at < 0) { shift = -at * height * .7f * power; scale = 1 - .1f * far * power; } break;
            case ZOOM: scale = 1 - .25f * far * power; break;
            case TILT: turn = 10f * at * power; scale = 1 - .08f * far * power; break;
            case FADE: alpha = 1 - far * power; break;
            default: break;
        }
        if (depth()) scale *= 1 - .1f * far;
        page.setCameraDistance(page.getResources().getDisplayMetrics().density * 8000);
        page.setPivotX(page.getWidth() / 2f);
        page.setPivotY(effect() == CUBE ? (at < 0 ? height : 0) : height / 2f);
        page.setScaleX(scale);
        page.setScaleY(scale);
        page.setRotationX(turnX);
        page.setRotation(turn);
        page.setTranslationY(shift);
        page.setAlpha(Math.max(0f, alpha));
        if (Build.VERSION.SDK_INT >= 31) {
            float radius = blur() && far > .02f && far < .98f ? 24f * far * Math.max(power, .3f) : 0f;
            page.setRenderEffect(radius > .5f
                    ? RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP) : null);
        }
    }
}
