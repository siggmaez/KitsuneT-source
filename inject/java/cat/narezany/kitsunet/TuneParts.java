package cat.narezany.kitsunet;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

final class TuneParts {
    private TuneParts() {}

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static int alpha(int colour, float amount) {
        return (colour & 0xFFFFFF) | (Math.round(255 * Math.max(0, Math.min(1, amount))) << 24);
    }

    static int blend(int a, int b, float t) {
        return Expressive.mix(a, b, t);
    }

    static final class Wave extends View {
        interface Listener {
            void moved(float progress);

            void ended(float progress);
        }

        private final Paint active = new Paint(Paint.ANTI_ALIAS_FLAG), inactive = new Paint(Paint.ANTI_ALIAS_FLAG), thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint time = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path wave = new Path();
        private Listener listener;
        private float progress, dragProgress, amplitude, phase, thumbScale = 1f;
        private boolean dragging, playing, times = true;
        private long duration, lastFrame;

        Wave(Context context) {
            super(context);
            active.setStyle(Paint.Style.STROKE);
            active.setStrokeCap(Paint.Cap.ROUND);
            active.setStrokeJoin(Paint.Join.ROUND);
            active.setStrokeWidth(dp(context, 4));
            inactive.setStyle(Paint.Style.STROKE);
            inactive.setStrokeCap(Paint.Cap.ROUND);
            inactive.setStrokeWidth(dp(context, 4));
            time.setTextSize(dp(context, 12));
            time.setFontFeatureSettings("tnum");
        }

        void listener(Listener listener) {
            this.listener = listener;
        }

        void colours(int on, int off, int text) {
            active.setColor(on);
            thumb.setColor(on);
            inactive.setColor(off);
            time.setColor(text);
            invalidate();
        }

        void showTimes(boolean value) {
            times = value;
            requestLayout();
        }

        void duration(long ms) {
            if (duration == ms) return;
            duration = Math.max(0, ms);
            invalidate();
        }

        void progress(float value) {
            value = Math.max(0f, Math.min(1f, value));
            if (value == progress) return;
            progress = value;
            if (!dragging) invalidate();
        }

        boolean dragging() {
            return dragging;
        }

        float dragValue() {
            return dragProgress;
        }

        void playing(boolean value) {
            if (playing == value) return;
            playing = value;
            lastFrame = 0;
            invalidate();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(dp(getContext(), times ? 54 : 32), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Context c = getContext();
            long now = SystemClock.elapsedRealtime();
            float dt = lastFrame == 0 ? 0 : Math.min(64, now - lastFrame);
            lastFrame = now;
            float targetAmp = playing && !dragging ? 1f : 0f;
            if (amplitude < targetAmp) amplitude = Math.min(targetAmp, amplitude + dt / 350f);
            else if (amplitude > targetAmp) amplitude = Math.max(targetAmp, amplitude - dt / 350f);
            if (amplitude > 0) phase = (phase + (float) (2 * Math.PI) * dt / 1300f) % (float) (2 * Math.PI);
            float targetThumb = dragging ? 1.35f : 1f;
            if (thumbScale != targetThumb) {
                float step = dt / 150f * 0.35f;
                thumbScale = thumbScale < targetThumb ? Math.min(targetThumb, thumbScale + step) : Math.max(targetThumb, thumbScale - step);
            }
            float left = dp(c, 10), right = getWidth() - dp(c, 10), cy = dp(c, 16);
            float p = dragging ? dragProgress : progress;
            float x = left + (right - left) * p;
            float thumbR = dp(c, 7) * thumbScale, gap = dp(c, 4);
            float activeEnd = x - thumbR - gap;
            if (activeEnd > left) {
                if (amplitude <= 0.01f) canvas.drawLine(left, cy, activeEnd, cy, active);
                else {
                    float length = dp(c, 36), amp = dp(c, 3.2f) * amplitude, ramp = length / 2f, step = Math.max(1, dp(c, 1.5f));
                    wave.rewind();
                    for (float xi = left; ; xi += step) {
                        float cx = Math.min(xi, activeEnd);
                        float env = Math.min(1f, Math.min((cx - left) / ramp, (activeEnd - cx) / ramp));
                        float y = cy + amp * Math.max(0, env) * (float) Math.sin(2 * Math.PI * (cx - left) / length - phase);
                        if (cx == left) wave.moveTo(cx, y);
                        else wave.lineTo(cx, y);
                        if (cx >= activeEnd) break;
                    }
                    canvas.drawPath(wave, active);
                }
            }
            float inactiveStart = x + thumbR + gap;
            if (inactiveStart < right) canvas.drawLine(inactiveStart, cy, right, cy, inactive);
            if (right - x > thumbR + dp(c, 6)) canvas.drawCircle(right, cy, dp(c, 2), thumb);
            canvas.drawCircle(x, cy, thumbR, thumb);
            if (times && duration > 0) {
                long at = (long) (p * duration);
                String nowText = TuneViews.time(at), leftText = "-" + TuneViews.time(Math.max(0, duration - at));
                float baseline = getHeight() - dp(c, 6);
                canvas.drawText(nowText, left - dp(c, 2), baseline, time);
                canvas.drawText(leftText, right + dp(c, 2) - time.measureText(leftText), baseline, time);
            }
            if (amplitude > 0 || amplitude != targetAmp || thumbScale != targetThumb) {
                if (isAttachedToWindow() && getVisibility() == VISIBLE) postInvalidateOnAnimation();
            } else lastFrame = 0;
        }

        private float fromX(float x) {
            float left = dp(getContext(), 10), right = getWidth() - dp(getContext(), 10);
            return Math.max(0f, Math.min(1f, (x - left) / Math.max(1, right - left)));
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    dragging = true;
                    dragProgress = fromX(ev.getX());
                    lastFrame = 0;
                    if (listener != null) listener.moved(dragProgress);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging) return false;
                    dragProgress = fromX(ev.getX());
                    if (listener != null) listener.moved(dragProgress);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragging) return false;
                    dragProgress = fromX(ev.getX());
                    progress = dragProgress;
                    dragging = false;
                    if (listener != null) listener.ended(progress);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    invalidate();
                    return true;
            }
            return false;
        }
    }

    static final class Button extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        final ImageView icon;
        private float corner = 0.5f, rest = 0.5f, pressedCorner = 0.22f, pressScale = 0.92f;
        private boolean wasPressed;
        private ValueAnimator spring;
        private String glyph;
        private int ink = 0xFFFFFFFF;
        private Spinner spinner;

        Button(Context context, int iconDp) {
            super(context);
            setWillNotDraw(false);
            setClickable(true);
            icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            addView(icon, new LayoutParams(dp(context, iconDp), dp(context, iconDp), Gravity.CENTER));
            paint.setColor(Color.TRANSPARENT);
        }

        void glyph(String name) {
            if (name.equals(glyph)) return;
            glyph = name;
            icon.setImageDrawable(SettingsGlyph.make(name, ink));
        }

        void drawable(Drawable drawable) {
            glyph = null;
            icon.setImageDrawable(drawable);
            if (drawable != null) drawable.setColorFilter(new android.graphics.PorterDuffColorFilter(ink, android.graphics.PorterDuff.Mode.SRC_IN));
        }

        void colours(int fill, int ink) {
            paint.setColor(fill);
            if (this.ink != ink) {
                this.ink = ink;
                if (glyph != null) icon.setImageDrawable(SettingsGlyph.make(glyph, ink));
                else if (icon.getDrawable() != null) icon.getDrawable().setColorFilter(new android.graphics.PorterDuffColorFilter(ink, android.graphics.PorterDuff.Mode.SRC_IN));
            }
            if (spinner != null) spinner.colour(ink);
            invalidate();
        }

        void loading(boolean on) {
            if (on && spinner == null) {
                spinner = new Spinner(getContext());
                spinner.colour(ink);
                int side = Math.round(icon.getLayoutParams().width * 1.1f);
                addView(spinner, new LayoutParams(side, side, Gravity.CENTER));
            }
            if (spinner != null) spinner.setVisibility(on ? VISIBLE : GONE);
            icon.setVisibility(on ? INVISIBLE : VISIBLE);
        }

        void shape(float restValue, float pressedValue, boolean animate) {
            pressedCorner = pressedValue;
            if (rest == restValue && (animate || corner == restValue)) return;
            rest = restValue;
            if (animate && isAttachedToWindow()) springTo(isPressed() ? pressedCorner : rest, true);
            else {
                if (spring != null) spring.cancel();
                corner = isPressed() ? pressedCorner : rest;
                invalidate();
            }
        }

        void pressScale(float value) {
            pressScale = value;
        }

        private void springTo(float value, boolean bouncy) {
            if (spring != null) spring.cancel();
            spring = ValueAnimator.ofFloat(corner, value);
            spring.setDuration(bouncy ? 420 : 160);
            spring.setInterpolator(bouncy ? new OvershootInterpolator(2.4f) : null);
            spring.addUpdateListener(a -> {
                corner = (float) a.getAnimatedValue();
                invalidate();
            });
            spring.start();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            boolean pressed = isPressed();
            if (pressed == wasPressed) return;
            wasPressed = pressed;
            if (!Motion.enabled(getContext())) return;
            springTo(pressed ? pressedCorner : rest, !pressed);
            animate().cancel();
            animate().scaleX(pressed ? pressScale : 1f).scaleY(pressed ? pressScale : 1f)
                    .setDuration(pressed ? 90 : 260).setInterpolator(pressed ? null : new OvershootInterpolator(2.2f)).start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (Color.alpha(paint.getColor()) == 0) return;
            rect.set(0, 0, getWidth(), getHeight());
            float r = Math.max(0, Math.min(0.5f, corner)) * Math.min(getWidth(), getHeight());
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }

    static final class Spinner extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int colour = 0xFFFFFFFF;

        Spinner(Context context) {
            super(context);
        }

        void colour(int value) {
            colour = value;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            long now = SystemClock.uptimeMillis();
            int shapes = 7;
            float along = (now % (650L * shapes)) / 650f;
            int from = (int) along, to = (from + 1) % shapes;
            float t = along - from;
            float eased = t <= 0 ? 0 : t >= 1 ? 1 : (float) (1 - Math.pow(1 - t, 3) * Math.cos(t * Math.PI * 1.5));
            float angle = (float) Math.toRadians((now / 650L % 360 + eased) * 50);
            float size = Math.min(w, h) * 0.46f;
            path.rewind();
            for (int i = 0; i < 96; i++) {
                double around = 2 * Math.PI * i / 96;
                float one = radius(from, around);
                float radius = (one + (radius(to, around) - one) * eased) * size;
                float x = w / 2f + radius * (float) Math.cos(around + angle);
                float y = h / 2f + radius * (float) Math.sin(around + angle);
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
            paint.setColor(colour);
            canvas.drawPath(path, paint);
            if (isShown()) postInvalidateOnAnimation();
        }

        private static float radius(int shape, double a) {
            switch (shape) {
                case 0: return 0.78f + 0.22f * (float) Math.pow(Math.abs(Math.cos(a * 4)), 3);
                case 1: return 0.86f + 0.14f * (float) Math.cos(a * 6);
                case 2: return 0.84f + 0.16f * (float) Math.cos(a * 4);
                case 3: return 0.82f + 0.18f * (float) Math.cos(a * 8);
                case 4: return 0.9f + 0.1f * (float) Math.cos(a * 3);
                case 5: return 0.8f + 0.2f * (float) Math.pow(Math.abs(Math.sin(a * 5)), 2);
                default: return 0.88f + 0.12f * (float) Math.cos(a * 10);
            }
        }
    }

    static final class Ambient extends View {
        private static final int SIZE = 64, INNER = 34;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rect = new RectF();
        private final Rect anchorRect = new Rect();
        private final Handler main = new Handler(Looper.getMainLooper());
        private View anchor;
        private Bitmap glow, oldGlow;
        private long fadeStart;
        private float strength = 1f, modeFactor = 1f;
        private boolean breathing;
        private int generation;
        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                breathe();
                if (breathing) main.postDelayed(this, 50);
            }
        };

        Ambient(Context context) {
            super(context);
        }

        void anchor(View view) {
            anchor = view;
            view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> invalidate());
        }

        void strength(float value) {
            strength = value;
            breathe();
        }

        void mode(float value) {
            if (modeFactor == value) return;
            final float from = modeFactor;
            ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(300);
            animator.addUpdateListener(a -> {
                modeFactor = from + (value - from) * (float) a.getAnimatedValue();
                breathe();
            });
            animator.start();
        }

        void breathing(boolean on) {
            if (breathing == on) return;
            breathing = on;
            main.removeCallbacks(tick);
            if (on && isAttachedToWindow()) tick.run();
        }

        private void breathe() {
            float t = 0.5f;
            if (breathing) t = (float) (Math.sin(2 * Math.PI * (SystemClock.elapsedRealtime() % 7000) / 7000) + 1) / 2f;
            setAlpha(strength * modeFactor * (0.72f + 0.28f * t));
            float scale = 1f + 0.06f * t;
            setScaleX(scale);
            setScaleY(scale);
        }

        void source(final Bitmap small) {
            final int gen = ++generation;
            if (small == null || small.isRecycled()) {
                swap(null);
                return;
            }
            Net.away("ambient", () -> {
                Bitmap made = null;
                try {
                    made = glow(small);
                } catch (Throwable ignored) {
                }
                final Bitmap result = made;
                main.post(() -> {
                    if (gen == generation) swap(result);
                });
            });
        }

        private void swap(Bitmap next) {
            oldGlow = glow;
            glow = next;
            fadeStart = SystemClock.elapsedRealtime();
            invalidate();
        }

        private static Bitmap glow(Bitmap small) {
            Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            ColorMatrix matrix = new ColorMatrix();
            matrix.setSaturation(1.35f);
            p.setColorFilter(new ColorMatrixColorFilter(matrix));
            int off = (SIZE - INNER) / 2;
            canvas.drawBitmap(small, null, new Rect(off, off, off + INNER, off + INNER), p);
            int[] px = new int[SIZE * SIZE];
            out.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
            blur(px, SIZE, SIZE, 7);
            blur(px, SIZE, SIZE, 7);
            blur(px, SIZE, SIZE, 6);
            out.setPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
            return out;
        }

        private static void blur(int[] px, int w, int h, int r) {
            float[] a = new float[w * h], rr = new float[w * h], g = new float[w * h], b = new float[w * h];
            for (int i = 0; i < px.length; i++) {
                int c = px[i];
                float al = (c >>> 24) / 255f;
                a[i] = al;
                rr[i] = ((c >> 16) & 0xff) * al;
                g[i] = ((c >> 8) & 0xff) * al;
                b[i] = (c & 0xff) * al;
            }
            pass(a, rr, g, b, w, h, r, true);
            pass(a, rr, g, b, w, h, r, false);
            for (int i = 0; i < px.length; i++) {
                float al = a[i];
                if (al <= 0.001f) {
                    px[i] = 0;
                    continue;
                }
                px[i] = (Math.min(255, Math.round(al * 255)) << 24) | (Math.min(255, Math.round(rr[i] / al)) << 16)
                        | (Math.min(255, Math.round(g[i] / al)) << 8) | Math.min(255, Math.round(b[i] / al));
            }
        }

        private static void pass(float[] a, float[] r, float[] g, float[] b, int w, int h, int radius, boolean horizontal) {
            int len = horizontal ? w : h, lines = horizontal ? h : w;
            float[] ta = new float[len], tr = new float[len], tg = new float[len], tb = new float[len];
            float div = 2 * radius + 1;
            for (int line = 0; line < lines; line++) {
                for (int i = 0; i < len; i++) {
                    float sa = 0, sr = 0, sg = 0, sb = 0;
                    for (int k = -radius; k <= radius; k++) {
                        int j = i + k;
                        if (j < 0 || j >= len) continue;
                        int idx = horizontal ? line * w + j : j * w + line;
                        sa += a[idx];
                        sr += r[idx];
                        sg += g[idx];
                        sb += b[idx];
                    }
                    ta[i] = sa / div;
                    tr[i] = sr / div;
                    tg[i] = sg / div;
                    tb[i] = sb / div;
                }
                for (int i = 0; i < len; i++) {
                    int idx = horizontal ? line * w + i : i * w + line;
                    a[idx] = ta[i];
                    r[idx] = tr[i];
                    g[idx] = tg[i];
                    b[idx] = tb[i];
                }
            }
        }

        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            main.removeCallbacks(tick);
            if (breathing) tick.run();
            else breathe();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            main.removeCallbacks(tick);
        }

        private boolean findAnchor() {
            if (anchor == null || anchor.getWidth() == 0) return false;
            float x = 0, y = 0;
            View v = anchor;
            while (v != null && v != getParent()) {
                x += v.getLeft() + v.getTranslationX();
                y += v.getTop() + v.getTranslationY();
                v = v.getParent() instanceof View ? (View) v.getParent() : null;
            }
            if (v == null) return false;
            x -= getLeft();
            y -= getTop();
            anchorRect.set((int) x, (int) y, (int) x + anchor.getWidth(), (int) y + anchor.getHeight());
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (glow == null && oldGlow == null) return;
            if (!findAnchor()) return;
            float side = Math.max(anchorRect.width(), anchorRect.height()), grow = side * 0.62f;
            rect.set(anchorRect.left - grow, anchorRect.top - grow, anchorRect.right + grow, anchorRect.bottom + grow);
            if (getPivotX() != rect.centerX()) setPivotX(rect.centerX());
            if (getPivotY() != rect.centerY()) setPivotY(rect.centerY());
            float fade = Math.min(1f, (SystemClock.elapsedRealtime() - fadeStart) / 700f);
            if (oldGlow != null && fade < 1f) {
                paint.setAlpha((int) (255 * (1f - fade)));
                canvas.drawBitmap(oldGlow, null, rect, paint);
            }
            if (glow != null) {
                paint.setAlpha((int) (255 * fade));
                canvas.drawBitmap(glow, null, rect, paint);
            }
            if (fade < 1f) invalidate();
            else oldGlow = null;
        }
    }

    static final class Letter extends Drawable {
        private final String glyph;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final Rect ink = new Rect();
        private final float fill;
        private int measuredFor = -1;

        Letter(String glyph, float fill) {
            this.glyph = glyph;
            this.fill = fill;
            paint.setColor(Color.WHITE);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int side = Math.min(b.width(), b.height());
            if (side <= 0) return;
            if (measuredFor != side) {
                measuredFor = side;
                paint.setTextSize(100);
                paint.getTextBounds(glyph, 0, glyph.length(), ink);
                float big = Math.max(1, Math.max(ink.width(), ink.height()));
                paint.setTextSize(100f * side * fill / big);
                paint.getTextBounds(glyph, 0, glyph.length(), ink);
            }
            canvas.drawText(glyph, b.exactCenterX() - ink.left - ink.width() / 2f, b.exactCenterY() - ink.top - ink.height() / 2f, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    static final class Scheme {
        int bg, base, text, gray, primary, onPrimary, container, onContainer, track;

        Scheme blend(Scheme to, float t) {
            Scheme s = new Scheme();
            s.bg = blend(bg, to.bg, t);
            s.base = blend(base, to.base, t);
            s.text = blend(text, to.text, t);
            s.gray = blend(gray, to.gray, t);
            s.primary = blend(primary, to.primary, t);
            s.onPrimary = blend(onPrimary, to.onPrimary, t);
            s.container = blend(container, to.container, t);
            s.onContainer = blend(onContainer, to.onContainer, t);
            s.track = blend(track, to.track, t);
            return s;
        }

        private static int blend(int a, int b, float t) {
            return Expressive.mix(a, b, t);
        }

        static Scheme of(int seed, int bg, int base, boolean dark) {
            float[] v = new float[3];
            android.graphics.Color.colorToHSV(seed, v);
            float h = v[0], sat = Math.min(v[1], 0.8f);
            Scheme s = new Scheme();
            s.bg = bg;
            s.base = base;
            s.text = dark ? 0xFFF1F1F1 : 0xFF161616;
            s.gray = dark ? 0xFFB5B5B5 : 0xFF5A5A5A;
            if (dark) {
                s.primary = hsl(h, sat, 0.78f);
                s.onPrimary = hsl(h, sat * 0.9f, 0.16f);
                s.container = hsl(h, sat * 0.55f, 0.28f);
                s.onContainer = hsl(h, sat * 0.5f, 0.9f);
            } else {
                s.primary = hsl(h, sat, 0.38f);
                s.onPrimary = 0xFFFFFFFF;
                s.container = hsl(h, sat * 0.6f, 0.86f);
                s.onContainer = hsl(h, sat * 0.6f, 0.14f);
            }
            s.track = Expressive.mix(bg, s.primary, dark ? 0.26f : 0.22f);
            return s;
        }

        static int hsl(float h, float s, float l) {
            s = Math.max(0, Math.min(1, s));
            l = Math.max(0, Math.min(1, l));
            float c = (1 - Math.abs(2 * l - 1)) * s, x = c * (1 - Math.abs((h / 60f) % 2 - 1)), m = l - c / 2;
            float r, g, b;
            if (h < 60) { r = c; g = x; b = 0; }
            else if (h < 120) { r = x; g = c; b = 0; }
            else if (h < 180) { r = 0; g = c; b = x; }
            else if (h < 240) { r = 0; g = x; b = c; }
            else if (h < 300) { r = x; g = 0; b = c; }
            else { r = c; g = 0; b = x; }
            return 0xFF000000 | (Math.round((r + m) * 255) << 16) | (Math.round((g + m) * 255) << 8) | Math.round((b + m) * 255);
        }

        static int[] picked(Bitmap small) {
            int w = small.getWidth(), h = small.getHeight();
            int[] px = new int[w * h];
            small.getPixels(px, 0, w, 0, 0, w, h);
            float[] bins = new float[36];
            float[] hsv = new float[3];
            long r = 0, g = 0, b = 0;
            for (int c : px) {
                r += (c >> 16) & 0xFF;
                g += (c >> 8) & 0xFF;
                b += c & 0xFF;
                Color.colorToHSV(c, hsv);
                if (hsv[1] < 0.18f || hsv[2] < 0.15f) continue;
                bins[(int) (hsv[0] / 10) % 36] += hsv[1] * hsv[2];
            }
            int best = -1;
            for (int i = 0; i < bins.length; i++) if (best < 0 || bins[i] > bins[best]) best = i;
            int n = Math.max(1, px.length);
            int average = 0xFF000000 | ((int) (r / n) << 16) | ((int) (g / n) << 8) | (int) (b / n);
            int seed = best >= 0 && bins[best] > n * 0.02f ? Color.HSVToColor(new float[]{best * 10 + 5, 0.7f, 0.8f}) : average;
            return new int[]{seed, average};
        }
    }
}
