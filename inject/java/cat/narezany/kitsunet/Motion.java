package cat.narezany.kitsunet;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

/**
 * The mod's movement: how a row answers a finger, and how one page gives way to the next.
 * With the phone's animations turned off everything happens at once.
 */
final class Motion {
    static final PathInterpolator OUT = new PathInterpolator(.2f, .8f, .2f, 1f);
    static final PathInterpolator IN = new PathInterpolator(.4f, 0f, 1f, 1f);
    static final PathInterpolator EMPHASIZED = new PathInterpolator(.05f, .7f, .1f, 1f);

    private static final long LEAVE = 100;
    private static final long ARRIVE = 280;

    private Motion() {}

    static boolean enabled(Context context) {
        // without a way to ask (old Android) the animations are taken to be on
        return Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled();
    }

    /** A length of time, or nothing when the phone's animations are off. */
    static long time(long wanted) {
        return Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled() ? wanted : 0;
    }

    /** Vibration may always be asked for: Android itself drops it when the person has turned it off. */
    static boolean haptics() {
        return true;
    }

    /** A ripple over whatever the view already wears, and a slight give under the finger. */
    static void press(final View view) {
        if (view == null) return;
        Drawable worn = view.getBackground();
        if (!(worn instanceof RippleDrawable)) {
            Drawable under = worn;
            if (under == null) under = new ColorDrawable(Color.TRANSPARENT);
            GradientDrawable mask = null;
            if (worn == null) {
                mask = new GradientDrawable();
                mask.setColor(Color.WHITE);
            }
            view.setBackground(new RippleDrawable(
                    android.content.res.ColorStateList.valueOf((Accent.colour() & 0xFFFFFF) | 0x33000000), under, mask));
        }
        touch(view);
    }

    /** Only the give: for views that draw their own answer. The touch is never consumed. */
    static void touch(final View view) {
        if (view == null) return;
        view.setOnTouchListener((pressed, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                // a view that cannot be clicked gets no "up", and would stay pushed in
                if (pressed.isClickable() && enabled(pressed.getContext())) scale(pressed, Design.style().press, 90);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                scale(pressed, 1f, 160);
            }
            return false;
        });
    }

    private static void scale(View view, float to, long duration) {
        view.animate().scaleX(to).scaleY(to).setDuration(duration).setInterpolator(OUT).start();
    }

    /** Words that have just changed come in rather than jump. */
    static void change(View view) {
        if (view == null || !enabled(view.getContext())) return;
        view.setAlpha(.2f);
        view.animate().alpha(1f).setDuration(180).setInterpolator(OUT).start();
    }

    /** The old page leaves to one side, `replace` puts the new one in, and it arrives from the other. */
    static void navigate(final View view, final float direction, final Runnable replace) {
        view.animate().withEndAction(null).cancel();
        if (!enabled(view.getContext())) {
            replace.run();
            return;
        }
        view.animate().alpha(0f).translationX(-direction * shift(view)).setDuration(LEAVE).setInterpolator(IN)
                .withEndAction(() -> {
                    replace.run();
                    enter(view, direction);
                }).start();
    }

    static void enter(View view, float direction) {
        view.animate().withEndAction(null).cancel();
        boolean moving = enabled(view.getContext());
        view.setAlpha(moving ? 0f : 1f);
        view.setTranslationX(moving ? direction * shift(view) : 0f);
        if (moving) view.animate().alpha(1f).translationX(0f).setDuration(ARRIVE).setInterpolator(EMPHASIZED).start();
    }

    private static float shift(View view) {
        return 32 * view.getResources().getDisplayMetrics().density;
    }

    /** Up from below its own height. Returns what starts it, or null when there is nothing to start. */
    static Runnable rise(final View view) {
        view.animate().withEndAction(null).cancel();
        if (!enabled(view.getContext())) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return null;
        }
        view.setAlpha(0f);
        Runnable start = () -> {
            if (!view.isAttachedToWindow()) return;
            view.setTranslationY(Math.max(view.getHeight(), 1));
            view.animate().alpha(1f).translationY(0f).setDuration(ARRIVE).setInterpolator(EMPHASIZED).start();
        };
        view.post(start);
        return start;
    }
}
