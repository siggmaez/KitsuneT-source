package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.Layout;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.text.style.CharacterStyle;
import android.text.style.UpdateAppearance;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;

import java.util.ArrayList;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * Typing animation, KitsuneT's own. A focused field gets a layer over its window: new letters
 * are hidden in the field and drawn on the layer while they arrive, erased ones leave as
 * particles, and the cursor is drawn there too. The switch is typing_anim.
 */
final class TextAnim {

    static final String PREFS = "kt_text_fx";

    private TextAnim() {}

    private static final WeakHashMap<EditText, Field> fields = new WeakHashMap<>();
    private static final WeakHashMap<Activity, ViewTreeObserver.OnGlobalFocusChangeListener> watched = new WeakHashMap<>();

    static boolean on() {
        return !Version.LITE && TypingAnim.on(TypingAnim.ON);
    }

    static void resumed(Activity activity) {
        if (!on()) return;
        try {
            if (!watched.containsKey(activity)) {
                ViewTreeObserver.OnGlobalFocusChangeListener listener = (was, now) -> {
                    Field old = was instanceof EditText ? fields.get(was) : null;
                    if (old != null) old.release();
                    if (now instanceof EditText && on()) attach((EditText) now);
                };
                activity.getWindow().getDecorView().getViewTreeObserver().addOnGlobalFocusChangeListener(listener);
                watched.put(activity, listener);
            }
            View focused = activity.getCurrentFocus();
            if (focused instanceof EditText) attach((EditText) focused);
        } catch (Throwable error) {
            Diary.note("text animation: " + error);
        }
    }

    static void destroyed(Activity activity) {
        try {
            ViewTreeObserver.OnGlobalFocusChangeListener listener = watched.remove(activity);
            if (listener != null)
                activity.getWindow().getDecorView().getViewTreeObserver().removeOnGlobalFocusChangeListener(listener);
        } catch (Throwable ignored) {}
    }

    static void set(boolean on) {
        TypingAnim.set(TypingAnim.ON, on);
        if (!on) for (Field field : new ArrayList<>(fields.values())) field.release();
    }

    private static void attach(EditText edit) {
        if (fields.containsKey(edit) || isPassword(edit.getInputType())) return;
        try {
            fields.put(edit, new Field(edit));
        } catch (Throwable error) {
            Diary.note("text animation: " + error);
        }
    }

    private static boolean isPassword(int type) {
        int kind = type & (android.text.InputType.TYPE_MASK_CLASS | android.text.InputType.TYPE_MASK_VARIATION);
        return kind == (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD)
                || kind == (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                || kind == (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                || kind == (android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }

    /** Keeps a letter out of the field while the layer draws it. */
    private static final class Hidden extends CharacterStyle implements UpdateAppearance {
        final long born = android.os.SystemClock.uptimeMillis();
        @Override public void updateDrawState(TextPaint paint) {
            paint.setShader(null);
            paint.setColor(0);
            paint.clearShadowLayer();
        }
    }

    /** The whole text in a gradient. */
    private static final class Tint extends CharacterStyle implements UpdateAppearance {
        final float width;
        Tint(float width) { this.width = Math.max(1f, width); }
        @Override public void updateDrawState(TextPaint paint) {
            paint.setShader(new LinearGradient(0, 0, width, 0,
                    new int[]{0xFF25F4EE, 0xFF8C7BFF, 0xFFFE2C55}, null, Shader.TileMode.CLAMP));
        }
    }

    private static final class Bit {
        float x, y, vx, vy, size, age, life, gravity, swirl, angle, spin;
        int colour, shape;
        String letter;
    }

    private static final class Field extends Drawable implements TextWatcher, Choreographer.FrameCallback,
            View.OnAttachStateChangeListener {
        // particle shapes
        private static final int DOT = 0, SNOW = 1, PETAL = 2, LETTER = 3, SMOKE = 4, BUBBLE = 5,
                STREAK = 6, HEART = 7, SQUARE = 8;
        private static final int MOST = 500;

        private final EditText edit;
        private final View root;
        private final SharedPreferences prefs;
        private final float dp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ArrayList<Bit> bits = new ArrayList<>();
        private final Random random = new Random();
        private final boolean hadCursor;
        private final Rect clip = new Rect();
        private final int[] at = new int[2], base = new int[2];
        private String removed = "";
        private float[] removedAt = new float[0];
        private float caretX = Float.NaN, caretY, tailX;
        private long last, typed;
        private boolean running, gone;

        Field(EditText edit) {
            this.edit = edit;
            this.root = edit.getRootView();
            this.prefs = edit.getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            this.dp = edit.getResources().getDisplayMetrics().density;
            this.hadCursor = edit.isCursorVisible();
            if (flag("caret", true)) edit.setCursorVisible(false);
            edit.addTextChangedListener(this);
            edit.addOnAttachStateChangeListener(this);
            root.getOverlay().add(this);
            tint();
            wake();
        }

        void release() {
            if (gone) return;
            gone = true;
            Choreographer.getInstance().removeFrameCallback(this);
            edit.removeTextChangedListener(this);
            edit.removeOnAttachStateChangeListener(this);
            edit.setCursorVisible(hadCursor);
            root.getOverlay().remove(this);
            Editable text = edit.getText();
            for (Hidden span : text.getSpans(0, text.length(), Hidden.class)) text.removeSpan(span);
            for (Tint span : text.getSpans(0, text.length(), Tint.class)) text.removeSpan(span);
            fields.remove(edit);
        }

        private boolean flag(String key, boolean fallback) { return prefs.getBoolean(key, fallback); }
        private int number(String key, int fallback) { return prefs.getInt(key, fallback); }

        private void tint() {
            Editable text = edit.getText();
            for (Tint span : text.getSpans(0, text.length(), Tint.class)) text.removeSpan(span);
            if (flag("gradient", false) && text.length() > 0)
                text.setSpan(new Tint(edit.getWidth()), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        /** Where character i stands on the layer: left x and baseline. */
        private float[] place(Layout layout, int i) {
            edit.getLocationInWindow(at);
            root.getLocationInWindow(base);
            int line = layout.getLineForOffset(i);
            return new float[]{
                    at[0] - base[0] + edit.getTotalPaddingLeft() - edit.getScrollX() + layout.getPrimaryHorizontal(i),
                    at[1] - base[1] + edit.getTotalPaddingTop() - edit.getScrollY() + layout.getLineBaseline(line)};
        }

        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            removed = "";
            try {
                Layout layout = edit.getLayout();
                if (count <= 0 || count > 2000 || layout == null) return;
                removed = s.subSequence(start, start + count).toString();
                removedAt = new float[count * 2];
                for (int i = 0; i < count; i++) {
                    float[] p = place(layout, start + i);
                    removedAt[i * 2] = p[0];
                    removedAt[i * 2 + 1] = p[1];
                }
            } catch (Throwable ignored) {
                removed = "";
            }
        }

        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
            try {
                String now = s.subSequence(start, start + count).toString();
                // a keyboard replaces the whole word it is composing: only the difference counts
                int same = 0;
                while (same < removed.length() && same < now.length() && removed.charAt(same) == now.charAt(same)) same++;
                if (same > 0 && Character.isHighSurrogate(now.charAt(same - 1))) same--;
                if (removed.length() > same) {
                    boolean sent = s.length() == 0 && removed.codePointCount(0, removed.length()) > 1;
                    if (sent ? flag("send", true) : flag("erase", true) || flag("fade", true)) leave(same, sent);
                    if (!sent && flag("haptic", false)) edit.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                }
                int added = now.length() - same;
                if (added > 0 && added <= 8) {
                    edit.getText().setSpan(new Hidden(), start + same, start + count, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    typed = android.os.SystemClock.uptimeMillis();
                }
            } catch (Throwable ignored) {}
            removed = "";
        }

        @Override public void afterTextChanged(Editable s) {
            tint();
            wake();
        }

        /** Erased or sent letters, turned into particles. */
        private void leave(int from, boolean sent) {
            int style = Math.max(0, Math.min(8, number("style", 0)));
            int preset = number("send_preset", 0);
            float speed = number("send_speed", 100) / 100f;
            float swirl = number("send_swirl", 100) / 100f;
            int direction = number("send_dir", 0);
            for (int i = from; i < removed.length() && bits.size() < MOST; ) {
                int code = removed.codePointAt(i);
                String letter = new String(Character.toChars(code));
                float x = removedAt[i * 2], y = removedAt[i * 2 + 1];
                i += Character.charCount(code);
                if (Character.isWhitespace(code)) continue;
                if (!sent && flag("fade", true)) {
                    Bit ghost = bit(x, y, LETTER, edit.getCurrentTextColor(), edit.getTextSize(), 0.3f);
                    ghost.letter = letter;
                    ghost.vy = -20 * dp;
                }
                if (!sent && !flag("erase", true)) continue;
                int amount = sent ? number("send_amount", 4) : number("amount", 6);
                int shape = sent
                        ? new int[]{DOT, LETTER, HEART, SQUARE, STREAK, SNOW}[Math.max(0, Math.min(5, number("send_shape", 0)))]
                        : new int[]{DOT, SNOW, PETAL, LETTER, LETTER, SQUARE, SMOKE, BUBBLE, STREAK}[style];
                if (shape == LETTER) amount = 1;
                for (int n = 0; n < amount && bits.size() < MOST; n++) {
                    float size = shape == LETTER ? edit.getTextSize() : shape == SMOKE ? 6 * dp
                            : (2 + random.nextFloat() * 2.5f) * dp;
                    Bit bit = bit(x + random.nextFloat() * 8 * dp, y - random.nextFloat() * edit.getTextSize() * .7f,
                            shape, colour(sent ? "send_palette" : "palette"), size, .55f + random.nextFloat() * .4f);
                    bit.letter = letter;
                    bit.vx = (random.nextFloat() - .5f) * 120 * dp;
                    bit.vy = (random.nextFloat() - .7f) * 120 * dp;
                    bit.gravity = 160 * dp;
                    bit.spin = (random.nextFloat() - .5f) * 360;
                    if (!sent) {
                        if (style == 1 || style == 2) { bit.gravity = 60 * dp; bit.life = 1.2f; }
                        if (style == 4) { bit.gravity = 900 * dp; bit.life = 1.1f; }
                        if (style == 5) { bit.vx *= .25f; bit.vy = random.nextFloat() * 30 * dp; bit.gravity = 500 * dp; }
                        if (style == 6 || style == 7) { bit.vx *= .3f; bit.vy = -random.nextFloat() * 60 * dp; bit.gravity = -40 * dp; }
                        continue;
                    }
                    bit.life += .4f;
                    float turning = 1.2f;
                    switch (preset) {
                        case 1: // upwards
                            bit.vy = -(180 + random.nextInt(160)) * dp; bit.gravity = -60 * dp; bit.vx *= .4f; break;
                        case 2: // burst
                            bit.vx *= 4; bit.vy *= 3; break;
                        case 3: // whirl
                            bit.gravity = 0; bit.vy = -120 * dp; turning = 6; break;
                        case 4: // comet
                            bit.vx = (220 + random.nextInt(200)) * dp; bit.vy = -(120 + random.nextInt(100)) * dp; break;
                        case 5: { // firework
                            double turn = random.nextFloat() * Math.PI * 2;
                            bit.vx = (float) Math.cos(turn) * 200 * dp;
                            bit.vy = (float) Math.sin(turn) * 200 * dp - 120 * dp;
                            break;
                        }
                        case 6: // rain
                            bit.vy = -40 * dp; bit.gravity = 700 * dp; break;
                        default: // fountain
                            bit.vy -= 150 * dp;
                    }
                    bit.vx *= speed;
                    bit.vy *= speed;
                    float sign = direction == 0 ? 1 : direction == 1 ? -1 : random.nextBoolean() ? 1 : -1;
                    bit.swirl = turning * swirl * sign;
                }
            }
        }

        private Bit bit(float x, float y, int shape, int colour, float size, float life) {
            Bit bit = new Bit();
            bit.x = x; bit.y = y; bit.shape = shape; bit.colour = colour; bit.size = size; bit.life = life;
            bits.add(bit);
            return bit;
        }

        private int colour(String key) {
            int which = Math.max(0, Math.min(4, number(key, 0)));
            if (which == 3) return android.graphics.Color.HSVToColor(new float[]{random.nextInt(360), .8f, 1f});
            if (which == 4) return edit.getCurrentTextColor();
            int[][] sets = {{0xFFFE2C55, 0xFF25F4EE}, {0xFF9B5CFF, 0xFF2D7BFF}, {0xFFFF4B2B, 0xFFFFC837}};
            return sets[which][random.nextInt(2)];
        }

        private int glowColour(long now) {
            int mode = Math.max(0, Math.min(7, number("glow_colour", 0)));
            if (mode == 0) return android.graphics.Color.HSVToColor(new float[]{(now / 4) % 360, .8f, 1f});
            int[] colours = {0, 0xFFFE2C55, 0xFF25F4EE, edit.getHighlightColor() | 0xFF000000,
                    0xFFFFD166, 0xFFFFFFFF, 0xFF39FF88, 0xFFB36BFF};
            return colours[mode];
        }

        private float ease(float t) {
            switch (number("easing", 4)) {
                case 1: return t;
                case 2: return 1 - (1 - t) * (1 - t) * (1 - t);
                case 3: { float u = t - 1; return 1 + u * u * (2.7f * u + 1.7f); }
                case 4: return t >= 1 ? 1 : (float) (1 - Math.exp(-6 * t) * Math.cos(10 * t));
                case 5: {
                    if (t < 1 / 2.75f) return 7.5625f * t * t;
                    if (t < 2 / 2.75f) { t -= 1.5f / 2.75f; return 7.5625f * t * t + .75f; }
                    t -= 2.25f / 2.75f;
                    return Math.min(1f, 7.5625f * t * t + .9375f);
                }
                default: return t * t * (3 - 2 * t);
            }
        }

        private void wake() {
            if (running || gone) return;
            running = true;
            last = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override public void doFrame(long nanos) {
            running = false;
            if (gone) return;
            float dt = last == 0 ? .016f : Math.min(.05f, (nanos - last) / 1e9f);
            for (int i = bits.size() - 1; i >= 0; i--) {
                Bit b = bits.get(i);
                b.age += dt;
                if (b.age >= b.life) { bits.remove(i); continue; }
                float turn = b.swirl * dt;
                if (turn != 0) {
                    float vx = (float) (b.vx * Math.cos(turn) - b.vy * Math.sin(turn));
                    b.vy = (float) (b.vx * Math.sin(turn) + b.vy * Math.cos(turn));
                    b.vx = vx;
                }
                b.vy += b.gravity * dt;
                b.x += b.vx * dt;
                b.y += b.vy * dt;
                b.angle += b.spin * dt;
            }
            setBounds(0, 0, root.getWidth(), root.getHeight());
            invalidateSelf();
            running = true;
            last = nanos;
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override public void draw(Canvas canvas) {
            try {
                if (!edit.isShown()) return;
                long now = android.os.SystemClock.uptimeMillis();
                Layout layout = edit.getLayout();
                if (layout != null && edit.getGlobalVisibleRect(clip)) {
                    edit.getLocationInWindow(at);
                    root.getLocationInWindow(base);
                    int left = at[0] - base[0], top = at[1] - base[1];
                    canvas.save();
                    canvas.clipRect(left, top - edit.getTextSize(), left + edit.getWidth(), top + edit.getHeight());
                    letters(canvas, layout, now);
                    if (flag("caret", true)) caret(canvas, layout, now);
                    canvas.restore();
                }
                for (Bit b : bits) particle(canvas, b);
            } catch (Throwable ignored) {}
        }

        private void letters(Canvas canvas, Layout layout, long now) {
            Editable text = edit.getText();
            int length = Math.max(80, number("duration", 260));
            boolean glow = flag("glow", false);
            for (Hidden span : text.getSpans(0, text.length(), Hidden.class)) {
                int from = text.getSpanStart(span), to = text.getSpanEnd(span);
                long age = now - span.born;
                if (from < 0 || age >= (glow ? Math.max(length, 1500) : length)) { text.removeSpan(span); continue; }
                float t = Math.min(1f, age / (float) length), e = ease(t);
                float[] p = place(layout, from);
                TextPaint ink = new TextPaint(edit.getPaint());
                ink.setColor(edit.getCurrentTextColor());
                if (flag("gradient", false)) new Tint(edit.getWidth()).updateDrawState(ink);
                ink.setAlpha((int) (255 * Math.min(1f, t * 2)));
                if (glow && age < 1500) ink.setShadowLayer(10 * dp * (1 - age / 1500f) + .1f, 0, 0, glowColour(now));
                float blur = flag("blur", true) ? number("blur_radius", 6) * dp * .5f * (1 - t) : 0;
                if (blur > .5f) ink.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
                String letter = text.subSequence(from, to).toString();
                float width = ink.measureText(letter);
                canvas.save();
                if (flag("slide", true)) canvas.translate(0, -edit.getTextSize() * (1 - e));
                if (flag("scale", true)) {
                    float size = .4f + .6f * e;
                    canvas.scale(size, size, p[0] + width / 2, p[1]);
                }
                canvas.rotate(number("tilt", 0) * (1 - e), p[0] + width / 2, p[1]);
                canvas.drawText(letter, p[0], p[1], ink);
                canvas.restore();
            }
        }

        private void caret(Canvas canvas, Layout layout, long now) {
            int where = edit.getSelectionEnd();
            if (where < 0 || !edit.isFocused()) return;
            float[] p = place(layout, where);
            if (Float.isNaN(caretX) || Math.abs(p[1] - caretY) > edit.getLineHeight() * 3) {
                caretX = tailX = p[0];
                caretY = p[1];
            }
            float pace = .04f + number("caret_speed", 25) / 100f * .6f;
            caretX += (p[0] - caretX) * pace;
            caretY += (p[1] - caretY) * pace;
            tailX += (caretX - tailX) * (flag("liquid", true) ? pace * .6f : 1f);
            float alpha = 1f;
            if (flag("blink", true) && now - typed > 500)
                alpha = .5f + .5f * (float) Math.cos((now - typed - 500) / 160.0);
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(0xFFFE2C55);
            paint.setAlpha((int) (255 * alpha));
            float size = edit.getTextSize(), wide = 2.2f * dp;
            canvas.drawRoundRect(Math.min(caretX, tailX), caretY - size * .95f, Math.max(caretX, tailX) + wide,
                    caretY + size * .25f, wide, wide, paint);
        }

        private void particle(Canvas canvas, Bit b) {
            float left = 1 - b.age / b.life;
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(b.colour);
            paint.setAlpha((int) (255 * left));
            float r = b.size;
            switch (b.shape) {
                case LETTER:
                    paint.setTextSize(r);
                    canvas.save();
                    canvas.rotate(b.angle * .3f, b.x, b.y);
                    canvas.drawText(b.letter, b.x, b.y, paint);
                    canvas.restore();
                    break;
                case SNOW:
                    paint.setStrokeWidth(dp);
                    for (int i = 0; i < 3; i++) {
                        double a = Math.toRadians(b.angle + i * 60);
                        float x = (float) Math.cos(a) * r * 1.6f, y = (float) Math.sin(a) * r * 1.6f;
                        canvas.drawLine(b.x - x, b.y - y, b.x + x, b.y + y, paint);
                    }
                    break;
                case PETAL:
                    canvas.save();
                    canvas.rotate(b.angle, b.x, b.y);
                    paint.setColor(0xFFFFB7C5);
                    paint.setAlpha((int) (255 * left));
                    canvas.drawOval(b.x - r * 1.8f, b.y - r, b.x + r * 1.8f, b.y + r, paint);
                    canvas.restore();
                    break;
                case SMOKE:
                    paint.setAlpha((int) (80 * left));
                    canvas.drawCircle(b.x, b.y, r * (2 - left), paint);
                    break;
                case BUBBLE:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp);
                    canvas.drawCircle(b.x, b.y, r * 1.6f, paint);
                    break;
                case STREAK:
                    paint.setStrokeWidth(r * .6f);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    canvas.drawLine(b.x, b.y, b.x - b.vx * .04f, b.y - b.vy * .04f, paint);
                    break;
                case HEART: {
                    canvas.drawCircle(b.x - r * .7f, b.y, r * .8f, paint);
                    canvas.drawCircle(b.x + r * .7f, b.y, r * .8f, paint);
                    android.graphics.Path tip = new android.graphics.Path();
                    tip.moveTo(b.x - r * 1.45f, b.y + r * .3f);
                    tip.lineTo(b.x, b.y + r * 1.9f);
                    tip.lineTo(b.x + r * 1.45f, b.y + r * .3f);
                    canvas.drawPath(tip, paint);
                    break;
                }
                case SQUARE:
                    canvas.drawRect(b.x, b.y, b.x + r, b.y + r, paint);
                    break;
                default:
                    canvas.drawCircle(b.x, b.y, r * (.5f + left * .5f), paint);
            }
        }

        @Override public void onViewAttachedToWindow(View v) {}
        @Override public void onViewDetachedFromWindow(View v) { release(); }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
