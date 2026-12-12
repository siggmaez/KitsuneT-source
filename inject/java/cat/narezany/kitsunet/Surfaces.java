package cat.narezany.kitsunet;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The surfaces of the three styles that are not made of a material:
 *
 *  - Neumorphism: the card is pressed out of the page it lies on, lit from the top left,
 *    shadowed to the bottom right. A card is cut off at its own edges, so the shadows are
 *    drawn inside them and the face is a little smaller.
 *  - Terminal: square, a thin line in the accent colour, and brackets at the corners.
 *  - Nothing: a plain face ringed by a line of dots, the way a dot-matrix display draws.
 *
 * Only cards, sheets and menus are drawn here; everything else is Material 3's, so the
 * three stay as fast and as safe as it is.
 */
final class Surfaces {

    private Surfaces() {}

    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path path = new Path();
    private static final RectF face = new RectF();

    /** The carousel's name for a base, and back. */
    static boolean is(String mode) {
        return "neumorph".equals(mode) || "terminal".equals(mode) || "nothing".equals(mode);
    }

    static int base(String mode) {
        return "terminal".equals(mode) ? UiStyle.TERMINAL : "nothing".equals(mode) ? UiStyle.NOTHING : UiStyle.NEUMORPH;
    }

    static synchronized void draw(Canvas canvas, RectF rect, float top, float bottom, int colour, float press,
                                  int base, float d) {
        if (base == UiStyle.TERMINAL) terminal(canvas, rect, colour, press, d);
        else if (base == UiStyle.NOTHING) nothing(canvas, rect, top, bottom, colour, press, d);
        else neumorph(canvas, rect, top, bottom, colour, press, d);
    }

    // ------------------------------------------------------------ helpers

    private static void shape(RectF r, float top, float bottom) {
        path.reset();
        float t = Math.min(top, Math.min(r.width(), r.height()) / 2f);
        float b = Math.min(bottom, Math.min(r.width(), r.height()) / 2f);
        path.addRoundRect(r, new float[] {t, t, t, t, b, b, b, b}, Path.Direction.CW);
    }

    private static int mix(int a, int b, float amount) {
        return Expressive.mix(a, b, amount);
    }

    private static boolean dark(int colour) {
        int r = (colour >> 16) & 0xFF, g = (colour >> 8) & 0xFF, b = colour & 0xFF;
        return 0.299f * r + 0.587f * g + 0.114f * b < 128f;
    }

    private static int alpha(int colour, int alpha) {
        return (colour & 0xFFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    // ------------------------------------------------------------ Neumorphism

    private static void neumorph(Canvas canvas, RectF rect, float top, float bottom, int colour, float press, float d) {
        int solid = colour | 0xFF000000;
        boolean night = dark(solid);
        float s = Math.max(2f * d, Math.min(6f * d, Math.min(rect.width(), rect.height()) / 8f));
        boolean pressed = press > 0.5f;
        int light = night ? mix(solid, 0xFFFFFFFF, 0.10f) : 0xFFFFFFFF;
        int shade = mix(solid, 0xFF000000, night ? 0.55f : 0.22f);
        paint.setStyle(Paint.Style.FILL);
        paint.setPathEffect(null);
        // soft shadows: a few rings, each fainter and further out
        for (int i = 3; i >= 1; i--) {
            float o = s * i / 3f * (pressed ? 0.4f : 1f);
            int fade = (int) ((pressed ? 50 : 110) / (float) i);
            face.set(rect.left + s - o, rect.top + s - o, rect.right - s - o, rect.bottom - s - o);
            shape(face, top, bottom);
            paint.setColor(alpha(light, night ? fade / 2 : fade));
            canvas.drawPath(path, paint);
            face.set(rect.left + s + o, rect.top + s + o, rect.right - s + o, rect.bottom - s + o);
            shape(face, top, bottom);
            paint.setColor(alpha(shade, fade));
            canvas.drawPath(path, paint);
        }
        face.set(rect.left + s, rect.top + s, rect.right - s, rect.bottom - s);
        shape(face, top, bottom);
        paint.setColor(pressed ? mix(solid, shade, 0.12f) : solid);
        canvas.drawPath(path, paint);
    }

    // ------------------------------------------------------------ Terminal

    private static void terminal(Canvas canvas, RectF rect, int colour, float press, float d) {
        int accent = Accent.colour();
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(press > 0.5f ? mix(colour | 0xFF000000, accent, 0.12f) : colour);
        canvas.drawRect(rect, paint);
        paint.setStyle(Paint.Style.STROKE);
        float line = Math.max(1f, d);
        paint.setStrokeWidth(line);
        paint.setColor(alpha(accent, 110));
        face.set(rect.left + line / 2f, rect.top + line / 2f, rect.right - line / 2f, rect.bottom - line / 2f);
        canvas.drawRect(face, paint);
        // brackets at the corners, the way a terminal frames a box
        float arm = Math.min(10f * d, Math.min(rect.width(), rect.height()) / 4f);
        paint.setStrokeWidth(2f * d);
        paint.setColor(accent);
        float l = face.left, t = face.top, r = face.right, b = face.bottom;
        canvas.drawLine(l, t, l + arm, t, paint);
        canvas.drawLine(l, t, l, t + arm, paint);
        canvas.drawLine(r, t, r - arm, t, paint);
        canvas.drawLine(r, t, r, t + arm, paint);
        canvas.drawLine(l, b, l + arm, b, paint);
        canvas.drawLine(l, b, l, b - arm, paint);
        canvas.drawLine(r, b, r - arm, b, paint);
        canvas.drawLine(r, b, r, b - arm, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    // ------------------------------------------------------------ Nothing

    private static void nothing(Canvas canvas, RectF rect, float top, float bottom, int colour, float press, float d) {
        int solid = colour | 0xFF000000;
        boolean night = dark(solid);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(press > 0.5f ? mix(solid, night ? 0xFFFFFFFF : 0xFF000000, 0.06f) : colour);
        shape(rect, top, bottom);
        canvas.drawPath(path, paint);
        // the ring of dots, a little inside the edge
        float dot = 2f * d, gap = 5f * d;
        face.set(rect.left + dot, rect.top + dot, rect.right - dot, rect.bottom - dot);
        shape(face, Math.max(0f, top - dot), Math.max(0f, bottom - dot));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dot);
        paint.setPathEffect(new DashPathEffect(new float[] {0.01f, gap}, 0f));
        paint.setColor(night ? 0x73FFFFFF : 0x59000000);
        canvas.drawPath(path, paint);
        paint.setPathEffect(null);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStyle(Paint.Style.FILL);
    }
}
