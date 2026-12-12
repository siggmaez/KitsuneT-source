package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.TransformationMethod;
import android.text.style.ReplacementSpan;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

final class MaterialSlop {

    private MaterialSlop() {}

    static final String KEY = "fun_material_slop";
    private static final String[] SHAPES = {"cookie", "clover", "burst", "sun", "pentagon", "hexagon", "square", "pill", "flower", "circle"};
    private static final int POINTS = 64;
    private static final long MORPH = 1400;
    private static int[] tones = new int[]{0xFFD0BCFF};
    private static int[] shells = new int[]{0xFF2B2930};
    private static long tonedAt;
    private static int tonedSeed;
    private static boolean tonedDark;

    private static boolean dark() {
        Context c = Kitsune.context();
        if (c == null) return true;
        int mode = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return mode != android.content.res.Configuration.UI_MODE_NIGHT_NO;
    }

    private static void retone() {
        long now = SystemClock.uptimeMillis();
        if (now - tonedAt < 1000) return;
        tonedAt = now;
        int seed = Accent.colour() | 0xFF000000;
        boolean dark = dark();
        if (seed == tonedSeed && dark == tonedDark && tones.length > 1) return;
        tonedSeed = seed;
        tonedDark = dark;
        tones = new int[]{
                MaterialSeeds.tone(seed, 48, 0, dark ? 80 : 40),
                MaterialSeeds.tone(seed, 16, 0, dark ? 80 : 40),
                MaterialSeeds.tone(seed, 32, 60, dark ? 80 : 40),
                MaterialSeeds.tone(seed, 48, 0, dark ? 90 : 30),
                MaterialSeeds.tone(seed, 32, 60, dark ? 70 : 50),
                MaterialSeeds.tone(seed, 16, 0, dark ? 70 : 50)};
        shells = new int[]{
                MaterialSeeds.tone(seed, 6, 0, dark ? 17 : 92),
                MaterialSeeds.tone(seed, 16, 0, dark ? 30 : 90),
                MaterialSeeds.tone(seed, 24, 60, dark ? 30 : 90),
                MaterialSeeds.tone(seed, 36, 0, dark ? 30 : 90),
                MaterialSeeds.tone(seed, 6, 0, dark ? 22 : 94)};
        for (View v : new ArrayList<>(CONTAINED.keySet())) contain(v, true);
    }

    private static int tone(int i) {
        int[] t = tones;
        return t[Math.floorMod(i, t.length)];
    }

    private static volatile int state = -1;
    private static final WeakHashMap<View, Boolean> LIVE = new WeakHashMap<>();
    private static final WeakHashMap<View, Squiggles> GROUPS = new WeakHashMap<>();
    private static final WeakHashMap<Activity, Watcher> WATCHERS = new WeakHashMap<>();
    private static boolean ticking;
    private static final Path MORPHED = new Path();
    private static long morphedAt = -1;
    private static int morphedSeed = -1;

    static boolean on() {
        int known = state;
        if (known < 0) {
            Context c = Kitsune.context();
            if (c == null) return false;
            try {
                known = c.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false) ? 1 : 0;
            } catch (Throwable error) {
                known = 0;
            }
            state = known;
        }
        return known == 1;
    }

    static void set(Context c, boolean on) {
        state = on ? 1 : 0;
        c.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply();
        Activity here = Watch.here();
        if (on) {
            if (here != null) resumed(here);
        } else {
            for (Watcher w : new ArrayList<>(WATCHERS.values())) w.detach();
            WATCHERS.clear();
            undress();
        }
    }

    static void resumed(Activity a) {
        if (a == null || !on() || WATCHERS.containsKey(a)) {
            if (a != null && on()) dressSoon(a);
            return;
        }
        try {
            Watcher w = new Watcher(a);
            WATCHERS.put(a, w);
            w.attach();
        } catch (Throwable error) {
            Diary.note("material slop: " + error);
        }
    }

    static void paused(Activity a) {
        Watcher w = WATCHERS.remove(a);
        if (w != null) w.detach();
    }

    private static void dressSoon(Activity a) {
        Watcher w = WATCHERS.get(a);
        if (w != null) w.soon();
    }

    private static final class Watcher implements ViewTreeObserver.OnGlobalLayoutListener {
        final WeakReference<Activity> activity;
        final WeakReference<View> decor;
        long last;
        boolean pending;
        final Runnable run = this::dress;

        Watcher(Activity a) {
            activity = new WeakReference<>(a);
            decor = new WeakReference<>(a.getWindow().getDecorView());
        }

        void attach() {
            View d = decor.get();
            if (d == null) return;
            d.getViewTreeObserver().addOnGlobalLayoutListener(this);
            soon();
        }

        void detach() {
            View d = decor.get();
            if (d == null) return;
            d.removeCallbacks(run);
            try { d.getViewTreeObserver().removeOnGlobalLayoutListener(this); } catch (Throwable ignored) {}
        }

        @Override public void onGlobalLayout() { soon(); }

        void soon() {
            View d = decor.get();
            if (d == null || pending) return;
            pending = true;
            long wait = Math.max(0, 250 - (SystemClock.uptimeMillis() - last));
            d.postDelayed(run, wait);
        }

        void dress() {
            pending = false;
            last = SystemClock.uptimeMillis();
            View d = decor.get();
            if (d == null || !on()) return;
            retone();
            try { walk(d, 0); } catch (Throwable error) { Diary.note("material slop walk: " + error); }
            tick();
        }
    }

    private static void walk(View v, int depth) {
        if (depth > 60 || v.getVisibility() != View.VISIBLE) return;
        if (v instanceof TextView && !(v instanceof EditText)) glyphs((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            if (listy(g)) for (int i = 0; i < g.getChildCount(); i++) contain(g.getChildAt(i), false);
            if (g.getChildCount() >= 2 && !GROUPS.containsKey(g)
                    && g.getWidth() >= g.getResources().getDisplayMetrics().widthPixels / 2) {
                Squiggles s = new Squiggles(g);
                GROUPS.put(g, s);
                s.setBounds(0, 0, 1 << 15, 1 << 15);
                g.getOverlay().add(s);
            }
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1);
        }
    }

    private static final WeakHashMap<View, Drawable[]> CONTAINED = new WeakHashMap<>();

    private static boolean listy(ViewGroup g) {
        if (g.getChildCount() < 2 || SPARED.containsKey(g)) return false;
        for (Class<?> k = g.getClass(); k != null && k != ViewGroup.class; k = k.getSuperclass()) {
            if (k.getName().endsWith("RecyclerView")) return true;
        }
        if (!(g instanceof android.widget.LinearLayout)) return false;
        if (((android.widget.LinearLayout) g).getOrientation() != android.widget.LinearLayout.VERTICAL) return false;
        return g.getChildCount() >= 3;
    }

    private static void contain(View v, boolean again) {
        if (v == null || SPARED.containsKey(v)) return;
        Drawable[] held = CONTAINED.get(v);
        if (held != null && !again) return;
        if (held == null) {
            Drawable back = v.getBackground();
            if (back != null && !(back instanceof android.graphics.drawable.ColorDrawable
                    && android.graphics.Color.alpha(((android.graphics.drawable.ColorDrawable) back).getColor()) < 40)) return;
            int screen = v.getResources().getDisplayMetrics().heightPixels;
            if (v.getHeight() > screen * 0.6f || v.getHeight() < 1) return;
            held = new Drawable[]{back};
            CONTAINED.put(v, held);
        }
        float dp = v.getResources().getDisplayMetrics().density;
        int seed = System.identityHashCode(v);
        android.graphics.drawable.GradientDrawable shell = new android.graphics.drawable.GradientDrawable();
        int[] s = shells;
        shell.setColor(s[Math.floorMod(seed, s.length)]);
        float big = 28 * dp, small = 6 * dp;
        boolean flip = (seed & 1) == 0;
        float[] corners = flip
                ? new float[]{big, big, small, small, big, big, small, small}
                : new float[]{small, small, big, big, small, small, big, big};
        shell.setCornerRadii(corners);
        if ((seed & 6) == 0) shell.setStroke((int) (2 * dp), tone(seed));
        int side = (int) (8 * dp), gap = (int) (3 * dp);
        v.setBackground(new android.graphics.drawable.InsetDrawable(shell, side, gap, side, gap));
    }

    private static final WeakHashMap<View, Boolean> SPARED = new WeakHashMap<>();

    static View spare(View v) {
        SPARED.put(v, Boolean.TRUE);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) spare(g.getChildAt(i));
        }
        return v;
    }

    private static void glyphs(TextView t) {
        if (SPARED.containsKey(t)) return;
        TransformationMethod now = t.getTransformationMethod();
        if (now instanceof Glyphs) {
            LIVE.put(t, Boolean.TRUE);
            return;
        }
        t.setTransformationMethod(new Glyphs(now));
        LIVE.put(t, Boolean.TRUE);
    }

    private static void undress() {
        for (View v : new ArrayList<>(LIVE.keySet())) {
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            TransformationMethod now = t.getTransformationMethod();
            if (now instanceof Glyphs) t.setTransformationMethod(((Glyphs) now).inner);
        }
        LIVE.clear();
        for (java.util.Map.Entry<View, Squiggles> e : new ArrayList<>(GROUPS.entrySet())) {
            try { ((ViewGroup) e.getKey()).getOverlay().remove(e.getValue()); } catch (Throwable ignored) {}
        }
        GROUPS.clear();
        for (java.util.Map.Entry<View, Drawable[]> e : new ArrayList<>(CONTAINED.entrySet())) {
            try { e.getKey().setBackground(e.getValue()[0]); } catch (Throwable ignored) {}
        }
        CONTAINED.clear();
    }

    private static void tick() {
        if (ticking) return;
        ticking = true;
        Choreographer.getInstance().postFrameCallbackDelayed(TICK, 40L);
    }

    private static final Choreographer.FrameCallback TICK = new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            ticking = false;
            if (!on()) return;
            boolean any = false;
            for (View v : new ArrayList<>(LIVE.keySet())) {
                if (v.isAttachedToWindow() && v.isShown()) { v.invalidate(); any = true; }
            }
            for (java.util.Map.Entry<View, Squiggles> e : new ArrayList<>(GROUPS.entrySet())) {
                View v = e.getKey();
                if (v.isAttachedToWindow() && v.isShown()) { e.getValue().invalidateSelf(); any = true; }
            }
            if (any) tick();
        }
    };

    private static final class Glyphs implements TransformationMethod {
        final TransformationMethod inner;

        Glyphs(TransformationMethod inner) { this.inner = inner; }

        @Override public CharSequence getTransformation(CharSequence source, View view) {
            CharSequence base = inner != null ? inner.getTransformation(source, view) : source;
            if (base == null || base.length() == 0 || !on()) return base;
            SpannableStringBuilder out = new SpannableStringBuilder(base);
            Spanned spans = out;
            int seed = System.identityHashCode(view);
            for (int i = 0; i < out.length(); i++) {
                char ch = out.charAt(i);
                if (Character.isWhitespace(ch) || Character.isSurrogate(ch)) continue;
                if (spans.getSpans(i, i + 1, ReplacementSpan.class).length > 0) continue;
                out.setSpan(new Letter(seed + i * 7919, ch), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            return out;
        }

        @Override public void onFocusChanged(View view, CharSequence sourceText, boolean focused, int direction, Rect previouslyFocusedRect) {
            if (inner != null) inner.onFocusChanged(view, sourceText, focused, direction, previouslyFocusedRect);
        }
    }

    private static final class Letter extends ReplacementSpan {
        final int seed;
        final char ch;
        final Path placed = new Path();
        final Matrix place = new Matrix();
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        Letter(int seed, char ch) {
            this.seed = seed;
            this.ch = ch;
        }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null) paint.getFontMetricsInt(fm);
            float w = paint.measureText(String.valueOf(ch));
            return (int) Math.ceil(Math.max(w, paint.getTextSize() * 0.62f));
        }

        @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            float size = paint.getTextSize();
            float w = getSize(paint, text, start, end, null);
            float r = Math.min(w, size * 0.8f) * 0.46f;
            float cx = x + w / 2f, cy = y - size * 0.36f;
            long now = SystemClock.uptimeMillis();
            fill.set(paint);
            fill.setStyle(Paint.Style.FILL);
            fill.setShader(null);
            fill.setColor(tone((int) (now / 700) + (seed & 0xff)));
            place.setScale(r, r);
            place.postRotate((now / 12f + (seed & 0x3f) * 9) % 360f);
            place.postTranslate(cx, cy);
            placed.rewind();
            placed.addPath(morph(now + (seed & 0x3ff) * 37L, seed & 0xffff), place);
            canvas.drawPath(placed, fill);
        }
    }

    static Path morph(long at, int seed) {
        Path out = new Path();
        long step = at / MORPH;
        float t = (at % MORPH) / (float) MORPH;
        t = t < 0.45f ? 0f : ease((t - 0.45f) / 0.55f);
        int from = (int) ((step + seed) % SHAPES.length);
        int to = (int) ((step + 1 + seed) % SHAPES.length);
        for (int i = 0; i < POINTS; i++) {
            double around = 2 * Math.PI * i / POINTS;
            float reach = reach(SHAPES[from], around) * (1 - t) + reach(SHAPES[to], around) * t;
            float px = (float) (reach * Math.sin(around)), py = (float) (-reach * Math.cos(around));
            if (i == 0) out.moveTo(px, py);
            else out.lineTo(px, py);
        }
        out.close();
        return out;
    }

    static Path avatar() {
        long now = SystemClock.uptimeMillis() / 33;
        synchronized (MORPHED) {
            if (morphedAt != now) {
                MORPHED.set(morph(now * 33, 3));
                morphedAt = now;
            }
            return new Path(MORPHED);
        }
    }

    private static float ease(float t) {
        return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    private static float reach(String shape, double around) {
        switch (shape) {
            case "square": return sided(4, around + Math.PI / 4);
            case "pill": return (float) Math.min(1.0, 0.62 / Math.max(0.01, Math.abs(Math.cos(around))));
            case "flower": return 0.78f + 0.22f * (float) Math.abs(Math.cos(3 * around));
            case "circle": return 1f;
            default: {
                float r = AvatarShape.reach(shape, around);
                return r > 0 ? r : 1f;
            }
        }
    }

    private static float sided(int sides, double around) {
        double slice = 2 * Math.PI / sides;
        double within = around % slice;
        if (within < 0) within += slice;
        double flat = Math.cos(Math.PI / sides) / Math.cos(within - slice / 2);
        double cap = 0.93, sharp = 30.0;
        double soft = -Math.log(Math.exp(-sharp * flat) + Math.exp(-sharp * cap)) / sharp;
        return (float) (soft / cap);
    }

    private static final class Squiggles extends Drawable {
        final WeakReference<ViewGroup> host;
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint blob = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path wave = new Path();
        final Path shape = new Path();
        final Matrix place = new Matrix();
        final float dp;

        Squiggles(ViewGroup g) {
            host = new WeakReference<>(g);
            dp = g.getResources().getDisplayMetrics().density;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeWidth(3 * dp);
        }

        @Override public void draw(Canvas canvas) {
            ViewGroup g = host.get();
            if (g == null || !on()) return;
            long now = SystemClock.uptimeMillis();
            float phase = (now % 1200) / 1200f * (float) (2 * Math.PI);
            int n = g.getChildCount();
            int drawn = 0;
            int seed = System.identityHashCode(g);
            float left = g.getScrollX(), right = left + g.getWidth();
            float topEdge = g.getScrollY(), bottomEdge = topEdge + g.getHeight();
            for (int i = 0; i + 1 < n && drawn < 8; i++) {
                View a = g.getChildAt(i), b = g.getChildAt(i + 1);
                if (a.getVisibility() != View.VISIBLE || b.getVisibility() != View.VISIBLE) continue;
                if (a.getHeight() < 40 * dp || b.getHeight() < 40 * dp) continue;
                if (b.getTop() < a.getBottom() - 2 * dp) continue;
                float y = (a.getBottom() + b.getTop()) / 2f;
                if (y < topEdge || y > bottomEdge) continue;
                line.setColor(tone(seed + i + (int) (now / 1500)));
                blob.setColor(tone(seed + i + 3));
                horizontal(canvas, left + 28 * dp, right - 28 * dp, y, phase + i);
                blobAt(canvas, left + 16 * dp, y, 6 * dp, now, seed + i);
                blobAt(canvas, right - 16 * dp, y, 6 * dp, now, seed + i + 3);
                drawn++;
            }
        }

        void horizontal(Canvas canvas, float x0, float x1, float y, float phase) {
            if (x1 - x0 < 8 * dp) return;
            wave.rewind();
            float amp = 2.5f * dp, len = 14 * dp;
            for (float x = x0; x <= x1; x += 2 * dp) {
                float yy = y + amp * (float) Math.sin((x - x0) / len * 2 * Math.PI + phase);
                if (x == x0) wave.moveTo(x, yy); else wave.lineTo(x, yy);
            }
            canvas.drawPath(wave, line);
        }

        void blobAt(Canvas canvas, float x, float y, float r, long now, int seed) {
            place.setScale(r, r);
            place.postRotate((now / 8f + (seed & 0x3f) * 11) % 360f);
            place.postTranslate(x, y);
            shape.rewind();
            shape.addPath(morph(now + (seed & 0x3ff) * 53L, seed & 0xffff), place);
            canvas.drawPath(shape, blob);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
