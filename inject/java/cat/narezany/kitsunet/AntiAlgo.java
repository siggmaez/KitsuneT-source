package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * "Анти-алгоритм": for a while the feed is less tailored, to step out of the
 * bubble. While it is on, every N-th recommended video is left out of each
 * page TikTok hands over, so what follows it is less of the same.
 *
 * Mixing in videos from other languages, regions or topics would need the
 * mod to ask TikTok's servers for them, which it does not do; putting a
 * random video in place of the one left out needs the same.
 * TODO: a random replacement once there is a way to have one without a request of our own.
 *
 * This is not "Скрывать карточки рекомендаций" (that removes suggested-account
 * cards for good) and not the simplified feed (that only changes how it looks).
 */
final class AntiAlgo {

    private AntiAlgo() {}

    static final String KEY_UNTIL = "anti_until";
    static final long FOREVER = Long.MAX_VALUE;

    private static int dropped;

    static long until() {
        android.content.SharedPreferences p = FoxStore.prefs();
        return p == null ? 0 : p.getLong(KEY_UNTIL, 0);
    }

    static boolean active() {
        long until = until();
        return until == FOREVER || until > System.currentTimeMillis();
    }

    /** Turns it on for [duration] ms, or until turned off with {@link #FOREVER}. */
    static void start(Context context, long duration) {
        long until = duration == FOREVER ? FOREVER : System.currentTimeMillis() + duration;
        FoxStore.prefs(context).edit().putLong(KEY_UNTIL, until).apply();
        Diary.note("anti-algorithm on until " + (until == FOREVER ? "turned off" : String.valueOf(until)));
        refreshIndicator();
    }

    static void stop(Context context) {
        FoxStore.prefs(context).edit().putLong(KEY_UNTIL, 0).apply();
        Diary.note("anti-algorithm off, " + dropped + " left out");
        refreshIndicator();
    }

    /** What is left of the time, as the indicator shows it. */
    static String remaining() {
        long until = until();
        if (until == FOREVER) return "до выключения";
        long left = Math.max(0, until - System.currentTimeMillis()) / 1000;
        long h = left / 3600, m = (left % 3600) / 60, s = left % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(java.util.Locale.ROOT, "%d:%02d", m, s);
    }

    /**
     * A page of the feed with about one in N recommended videos left out;
     * never an empty page. Which ones is decided by the video's own id, not
     * by a running count: TikTok may read the same page more than once, and
     * it must get the same list back every time.
     */
    static List filter(List items) {
        if (items == null || items.size() < 2 || !active()) return items;
        List kept = null;
        for (int i = 0; i < items.size(); i++) {
            Object item = items.get(i);
            if (leftOut(item)) {
                if (kept == null) {
                    kept = new ArrayList(items.size());
                    kept.addAll(items.subList(0, i));
                }
                dropped++;
            } else if (kept != null) {
                kept.add(item);
            }
        }
        return kept == null || kept.isEmpty() ? items : kept;
    }

    static boolean leftOut(Object item) {
        Object post = item instanceof com.ss.android.ugc.aweme.feed.model.Aweme ? item : NativeRead.get(item, "getAweme");
        if (post == null || Feed.advert(post)) return false;
        return skip(NativeRead.aid(post), FoxConfig.ANTI_SKIP_EVERY);
    }

    /** Pure: whether a video with this id is one of the one-in-[every] left out. */
    static boolean skip(String aid, int every) {
        if (aid == null || aid.length() == 0 || every < 2) return false;
        return (aid.hashCode() & 0x7fffffff) % every == 0;
    }

    // ------------------------------------------------------------ choosing

    /** The choice of how long: from the feed's actions and from the settings. */
    static void choose(final Activity activity) {
        if (activity == null) return;
        final boolean on = active();
        // the mod's own sheet, so it wears Material 3, Liquid Glass or Fluent like the rest
        Panel panel = Panel.with(activity, Skin.remembered(activity),
                on ? "Анти-алгоритм включён · " + remaining() : "Анти-алгоритм");
        panel.subtitle("Пока он включён, из ленты пропадает примерно каждое третье рекомендованное видео.");
        long until = until();
        panel.option("15 минут", false, false, () -> start(activity, FoxConfig.ANTI_SHORT_MS));
        panel.option("1 час", false, false, () -> start(activity, FoxConfig.ANTI_HOUR_MS));
        panel.option("До выключения", on && until == FOREVER, false, () -> start(activity, FOREVER));
        if (on) panel.danger("block", "Выключить", null, () -> stop(activity));
        panel.quiet(Text.CANCEL, null).show();
    }

    // ------------------------------------------------------------ the indicator

    private static final int TAG = 0x7e0f0a11;
    private static WeakReference<TextView> chip = new WeakReference<>(null);
    private static final Handler ticker = new Handler(Looper.getMainLooper());
    private static final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshIndicator();
        }
    };

    /** On the main screen: a small "Анти-алгоритм включён" chip with its timer, while it is on. */
    static void attach(Activity activity) {
        try {
            if (activity == null || !activity.getClass().getName().equals("com.ss.android.ugc.aweme.main.MainActivity")) return;
            ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            TextView view = (TextView) decor.findViewWithTag(TAG);
            if (view == null) {
                view = new TextView(activity);
                view.setTag(TAG);
                view.setTextColor(Color.WHITE);
                view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                int pad = (int) (8 * activity.getResources().getDisplayMetrics().density);
                view.setPadding(pad * 2, pad, pad * 2, pad);
                GradientDrawable back = new GradientDrawable();
                back.setColor(0xCC1B1F2A);
                back.setCornerRadius(pad * 3);
                view.setBackground(back);
                final Activity owner = activity;
                view.setOnClickListener(v -> choose(owner));
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                params.topMargin = pad * 12;
                decor.addView(view, params);
            }
            chip = new WeakReference<>(view);
            refreshIndicator();
        } catch (Throwable error) {
            Diary.note("anti-algorithm indicator: " + error);
        }
    }

    static void refreshIndicator() {
        ticker.removeCallbacks(tick);
        TextView view = chip.get();
        if (view == null) return;
        boolean on = active();
        view.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        view.setText("Анти-алгоритм включён · " + remaining());
        ticker.postDelayed(tick, 1000);
    }
}
