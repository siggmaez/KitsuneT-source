package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

final class HeroSquares extends View {
    private static final int COUNT = 16;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Random random = new Random();
    private static final float[] x = new float[COUNT], y = new float[COUNT], size = new float[COUNT],
            speed = new float[COUNT], turn = new float[COUNT], angle = new float[COUNT], strength = new float[COUNT];
    private final float density;
    private final int ink;
    private static boolean seeded;
    private static long last;
    private static int seededWidth;

    HeroSquares(Context context, int ink) {
        super(context);
        this.ink = ink & 0xFFFFFF;
        density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void seed(int one, boolean anywhere) {
        float w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        size[one] = density * (6 + random.nextFloat() * 16);
        x[one] = random.nextFloat() * w;
        y[one] = anywhere ? random.nextFloat() * h : h + size[one] + random.nextFloat() * h * 0.4f;
        speed[one] = density * (10 + random.nextFloat() * 22);
        turn[one] = (random.nextFloat() - 0.5f) * 50f;
        angle[one] = random.nextFloat() * 360f;
        strength[one] = 0.10f + random.nextFloat() * 0.16f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (getWidth() == 0 || getHeight() == 0) return;
        if (!seeded || seededWidth != getWidth()) {
            seededWidth = getWidth();
            for (int i = 0; i < COUNT; i++) seed(i, true);
            seeded = true;
            last = SystemClock.uptimeMillis();
        }
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        float h = getHeight();
        for (int i = 0; i < COUNT; i++) {
            y[i] -= speed[i] * dt;
            angle[i] += turn[i] * dt;
            if (y[i] < -size[i]) seed(i, false);
            float rise = 1f - Math.max(0f, Math.min(1f, y[i] / h));
            float fade = Math.min(1f, (1f - rise) * 3f) * Math.min(1f, (y[i] + size[i]) / (size[i] * 2f));
            int alpha = Math.round(255 * strength[i] * Math.max(0f, fade));
            if (alpha <= 0) continue;
            paint.setColor((alpha << 24) | ink);
            float s = size[i] / 2f;
            canvas.save();
            canvas.rotate(angle[i], x[i], y[i]);
            box.set(x[i] - s, y[i] - s, x[i] + s, y[i] + s);
            canvas.drawRoundRect(box, s * 0.45f, s * 0.45f, paint);
            canvas.restore();
        }
        if (isAttachedToWindow() && isShown()) postInvalidateOnAnimation();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        last = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility == VISIBLE && isAttachedToWindow()) {
            last = SystemClock.uptimeMillis();
            postInvalidateOnAnimation();
        }
    }
}
