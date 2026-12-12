package cat.narezany.kitsunet;

import android.animation.TimeInterpolator;
import android.graphics.Typeface;
import android.os.Build;
import android.util.TypedValue;
import android.widget.TextView;

final class M3Type {
    private M3Type() {}

    static final TimeInterpolator SPRING_SPATIAL = M3Type::spatialSpring;
    static final TimeInterpolator SPRING_EFFECTS = M3Type::effectsSpring;

    static void displaySmall(TextView view) { set(view, 36, 0f, 44, false, false); }
    static void headlineMedium(TextView view) { set(view, 28, 0f, 36, false, false); }
    static void headlineSmall(TextView view) { set(view, 24, 0f, 32, false, false); }
    static void headlineSmallEmphasized(TextView view) { set(view, 24, 0f, 32, true, true); }
    static void titleLarge(TextView view) { set(view, 22, 0f, 28, false, false); }
    static void titleMedium(TextView view) { set(view, 16, 0.15f, 24, true, false); }
    static void titleMediumEmphasized(TextView view) { set(view, 16, 0.15f, 24, true, true); }
    static void titleSmall(TextView view) { set(view, 14, 0.1f, 20, true, false); }
    static void bodyLarge(TextView view) { set(view, 16, 0.5f, 24, false, false); }
    static void bodyMedium(TextView view) { set(view, 14, 0.25f, 20, false, false); }
    static void bodySmall(TextView view) { set(view, 12, 0.4f, 16, false, false); }
    static void labelLarge(TextView view) { set(view, 14, 0.1f, 20, true, false); }
    static void labelLargeEmphasized(TextView view) { set(view, 14, 0.1f, 20, true, true); }
    static void labelMedium(TextView view) { set(view, 12, 0.5f, 16, true, false); }
    static void labelMediumEmphasized(TextView view) { set(view, 12, 0.5f, 16, true, true); }
    static void labelSmall(TextView view) { set(view, 11, 0.5f, 16, true, false); }

    static float spatialSpring(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        double decay = Math.exp(-6.2 * t);
        double wave = Math.cos(8.8 * t) + 0.7045 * Math.sin(8.8 * t);
        return (float) (1.0 - decay * wave);
    }

    static float effectsSpring(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        double decay = Math.exp(-8.5 * t);
        return (float) (1.0 - decay * (1.0 + 8.5 * t));
    }

    static void line(TextView view, float sp, float trackingSp) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setLetterSpacing(trackingSp / sp);
    }

    private static void set(TextView view, float sp, float trackingSp, float lineSp, boolean medium, boolean bold) {
        line(view, sp, trackingSp);
        view.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        int height = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, lineSp,
                view.getResources().getDisplayMetrics()));
        if (Build.VERSION.SDK_INT >= 28) {
            view.setLineHeight(height);
        } else {
            int natural = view.getPaint().getFontMetricsInt(null);
            view.setLineSpacing(Math.max(0, height - natural), 1f);
        }
    }
}
