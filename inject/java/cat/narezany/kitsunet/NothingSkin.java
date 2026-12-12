package cat.narezany.kitsunet;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Nothing style on TikTok's own screens: what stands out is drawn as a dot-matrix
 * display draws it. The buttons beside a video and their numbers, the words across the
 * top of the feed, a profile's numbers, headings, and the icons of the bars across the
 * top of a screen. The bottom bar does it in NavBar, with the same dots.
 *
 * How: the view is given a layer of its own and a foreground that keeps, of everything
 * drawn under it, only what falls on a grid of dots (DST_IN). Nothing is laid out again,
 * nothing TikTok draws is replaced, and taking the style off gives each view back the
 * foreground and layer it had.
 */
final class NothingSkin {

    private NothingSkin() {}

    /** Nothing's red, for the one mark that is chosen. */
    static final int RED = 0xFFD71921;

    static boolean on() {
        try {
            return !Version.LITE && Design.style().base == UiStyle.NOTHING;
        } catch (Throwable error) {
            return false;
        }
    }

    // ------------------------------------------------------------ the dots

    private static final Map<Integer, BitmapShader> TILES = new HashMap<Integer, BitmapShader>();

    /** A tile of one dot, [pitch] pixels square, repeated. */
    private static synchronized BitmapShader tile(int pitch) {
        pitch = Math.max(2, pitch);
        BitmapShader known = TILES.get(pitch);
        if (known != null) return known;
        Bitmap one = Bitmap.createBitmap(pitch, pitch, Bitmap.Config.ALPHA_8);
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(0xFFFFFFFF);
        new Canvas(one).drawCircle(pitch / 2f, pitch / 2f, pitch * 0.43f, dot);
        BitmapShader shader = new BitmapShader(one, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        TILES.put(pitch, shader);
        return shader;
    }

    private static final Paint MASK = new Paint();

    /** Keeps, of what is drawn in the layer under [box], only the dots. The caller holds the layer. */
    static void mask(Canvas canvas, RectF box, float pitch) {
        synchronized (MASK) {
            MASK.setShader(tile(Math.round(pitch)));
            MASK.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            canvas.drawRect(box, MASK);
        }
    }

    /** The foreground that turns a view into dots. */
    private static final class Dots extends Drawable {
        final float pitch;
        final Paint paint = new Paint();

        Dots(float pitch) {
            this.pitch = pitch;
            paint.setShader(tile(Math.round(pitch)));
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        @Override public void draw(Canvas canvas) {
            canvas.drawRect(getBounds(), paint);
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class Was {
        final Drawable foreground;
        final int layer;
        Was(View v) {
            foreground = v.getForeground();
            layer = v.getLayerType();
        }
    }

    private static final WeakHashMap<View, Was> DOTTED = new WeakHashMap<View, Was>();

    static void dot(View v, float pitch) {
        if (v == null || DOTTED.containsKey(v)) return;
        try {
            DOTTED.put(v, new Was(v));
            v.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            v.setForeground(new Dots(pitch));
        } catch (Throwable error) {
            DOTTED.remove(v);
        }
    }

    static void undot(View v) {
        Was was = DOTTED.remove(v);
        if (was == null) return;
        try {
            v.setForeground(was.foreground);
            v.setLayerType(was.layer, null);
        } catch (Throwable ignored) {
        }
    }

    private static void undotAll() {
        for (View v : DOTTED.keySet().toArray(new View[0])) if (v != null) undot(v);
    }

    // ------------------------------------------------------------ what is dotted

    private static int feedTop, statNumber;
    private static boolean named;

    private static void names(View root) {
        if (named) return;
        named = true;
        try {
            android.content.res.Resources r = root.getResources();
            String pack = root.getContext().getPackageName();
            feedTop = r.getIdentifier("uvh", "id", pack);
            statNumber = r.getIdentifier("t7t", "id", pack);
        } catch (Throwable ignored) {
        }
    }

    private static float pitchFor(TextView text) {
        float d = text.getResources().getDisplayMetrics().density;
        return Math.max(1.6f * d, Math.min(3f * d, text.getTextSize() / 8f));
    }

    private static void look(View root) {
        names(root);
        float d = root.getResources().getDisplayMetrics().density;
        // the like, comment, favourite and share buttons with their numbers
        for (View slot : FeedRail.views()) if (slot != null && slot.isAttachedToWindow()) dot(slot, 2.2f * d);
        walk(root, 0, d, false);
    }

    private static void walk(View v, int depth, float d, boolean words) {
        if (v == null || depth > 45 || v.getVisibility() != View.VISIBLE) return;
        int id = v.getId();
        if (id != View.NO_ID && id != 0) {
            if (id == statNumber && v instanceof TextView) {
                dot(v, pitchFor((TextView) v));
                return;
            }
            if (id == feedTop) words = true;
        }
        if (v instanceof android.view.TextureView || v instanceof android.view.SurfaceView) return;
        if (v instanceof TextView && !(v instanceof EditText)) {
            TextView text = (TextView) v;
            float sp = text.getTextSize() / text.getResources().getDisplayMetrics().scaledDensity;
            if (words || sp >= 20f) dot(v, pitchFor(text));
            return;
        }
        if (v instanceof ImageView && iconOfBar(v, d)) {
            dot(v, 1.8f * d);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1, d, words);
        }
    }

    /** A clickable icon of a bar across the top of a screen: small, near the top, not a picture. */
    private static boolean iconOfBar(View v, float d) {
        if (!v.isClickable() && !(v.getParent() instanceof View && ((View) v.getParent()).isClickable())) return false;
        if (v.getWidth() <= 0 || v.getWidth() > 48 * d || v.getHeight() > 48 * d) return false;
        Drawable shown = ((ImageView) v).getDrawable();
        if (shown == null || shown instanceof android.graphics.drawable.BitmapDrawable) return false;
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return at[1] < 140 * d;
    }

    // ------------------------------------------------------------ watching

    private static final int WATCHED = 0x4E6F5468;  // "NoTh"
    private static final long EVERY = 600L;

    private static final class Screen implements ViewTreeObserver.OnPreDrawListener {
        final WeakReference<View> root;
        long looked;
        boolean was;

        Screen(View root) {
            this.root = new WeakReference<View>(root);
        }

        @Override
        public boolean onPreDraw() {
            try {
                boolean now = on();
                if (!now) {
                    if (was) undotAll();
                    was = false;
                    return true;
                }
                was = true;
                long time = SystemClock.uptimeMillis();
                if (time - looked < EVERY) return true;
                looked = time;
                View view = root.get();
                if (view != null && view.isAttachedToWindow()) look(view);
            } catch (Throwable ignored) {
                // a screen taken apart mid-frame is looked at again on the next
            }
            return true;
        }
    }

    static void attach(Activity activity) {
        try {
            if (Version.LITE) return;
            View root = activity.getWindow().getDecorView();
            if (root.getTag(WATCHED) instanceof Screen) return;
            Screen screen = new Screen(root);
            root.setTag(WATCHED, screen);
            root.getViewTreeObserver().addOnPreDrawListener(screen);
        } catch (Throwable error) {
            Diary.detail("nothing: " + error);
        }
    }
}
