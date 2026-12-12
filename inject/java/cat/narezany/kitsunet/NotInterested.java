package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class NotInterested {
    private NotInterested() {}

    private static final int BUTTON = 0x4D617275;
    private static final int POST = 0x4D617276;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile Object service;
    private static volatile String lastSent;

    static void attach(final View like, final Object post) {
        if (like == null || !Dislike.on()) return;
        if (!place(like, post)) like.post(() -> {
            if (!place(like, post)) HookStatus.missing("not interested", "rail", "the like button is not in a column");
        });
    }

    private static boolean place(View like, Object post) {
        try {
            View slot = like;
            for (int i = 0; i < 4 && slot != null && !(slot.getParent() instanceof LinearLayout
                    && ((LinearLayout) slot.getParent()).getOrientation() == LinearLayout.VERTICAL); i++) {
                slot = slot.getParent() instanceof View ? (View) slot.getParent() : null;
            }
            if (slot == null || !(slot.getParent() instanceof LinearLayout)) return false;
            LinearLayout rail = (LinearLayout) slot.getParent();
            like = slot;
            int at = rail.indexOfChild(like);
            View next = at + 1 < rail.getChildCount() ? rail.getChildAt(at + 1) : null;
            View button = next != null && next.getTag(BUTTON) != null ? next : make(like.getContext(), like);
            if (button == null) return true;
            if (button != next) rail.addView(button, at + 1);
            button.setTag(POST, new WeakReference<Object>(post));
            button.setVisibility(like.getVisibility() == View.VISIBLE ? View.VISIBLE : View.GONE);
            HookStatus.bound("not interested", "rail");
        } catch (Throwable error) {
            HookStatus.failed("not interested", "rail", error);
        }
        return true;
    }

    private static View make(Context context, View like) {
        Drawable picture = picture(context);
        if (picture == null) picture = new Broken();
        float density = context.getResources().getDisplayMetrics().density;
        FrameLayout box = new FrameLayout(context);
        box.setTag(BUTTON, Boolean.TRUE);
        LinearLayout.LayoutParams place = like.getLayoutParams() instanceof LinearLayout.LayoutParams
                ? new LinearLayout.LayoutParams((LinearLayout.LayoutParams) like.getLayoutParams())
                : new LinearLayout.LayoutParams(Math.round(70 * density), 0);
        place.width = ViewGroup.LayoutParams.MATCH_PARENT;
        place.height = Math.round(60 * density);
        place.topMargin = 0;
        place.bottomMargin = 0;
        box.setLayoutParams(place);
        final ImageView icon = new ImageView(context);
        icon.setImageDrawable(picture);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setAlpha(0.9f);
        FrameLayout.LayoutParams iconPlace = new FrameLayout.LayoutParams(Math.round(34 * density), Math.round(34 * density), Gravity.CENTER);
        box.addView(icon, iconPlace);
        box.setContentDescription(Local.of("Не интересно"));
        box.setClickable(false);
        final View slot = like;
        box.addOnLayoutChangeListener((view, l, top, r, b, ol, ot, or, ob) -> align(slot, icon));
        buttons.put(box, Boolean.TRUE);
        guard(context);
        return box;
    }

    private static final class Broken extends Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path heart = new android.graphics.Path(), crack = new android.graphics.Path();

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect box = getBounds();
            float w = box.width(), h = box.height(), x = box.left, y = box.top;
            heart.reset();
            heart.moveTo(x + w * 0.5f, y + h * 0.9f);
            heart.cubicTo(x + w * 0.05f, y + h * 0.6f, x - w * 0.02f, y + h * 0.22f, x + w * 0.27f, y + h * 0.12f);
            heart.cubicTo(x + w * 0.4f, y + h * 0.08f, x + w * 0.47f, y + h * 0.17f, x + w * 0.5f, y + h * 0.24f);
            heart.cubicTo(x + w * 0.53f, y + h * 0.17f, x + w * 0.6f, y + h * 0.08f, x + w * 0.73f, y + h * 0.12f);
            heart.cubicTo(x + w * 1.02f, y + h * 0.22f, x + w * 0.95f, y + h * 0.6f, x + w * 0.5f, y + h * 0.9f);
            heart.close();
            crack.reset();
            crack.moveTo(x + w * 0.5f, y + h * 0.2f);
            crack.lineTo(x + w * 0.41f, y + h * 0.42f);
            crack.lineTo(x + w * 0.57f, y + h * 0.53f);
            crack.lineTo(x + w * 0.44f, y + h * 0.72f);
            crack.lineTo(x + w * 0.5f, y + h * 0.95f);
            int saved = canvas.saveLayer(x - w * 0.2f, y - h * 0.2f, x + w * 1.2f, y + h * 1.2f, null);
            paint.setXfermode(null);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            paint.setShadowLayer(w * 0.06f, 0, w * 0.02f, 0x55000000);
            canvas.drawPath(heart, paint);
            paint.clearShadowLayer();
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(w * 0.08f);
            paint.setStrokeJoin(android.graphics.Paint.Join.MITER);
            paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
            canvas.drawPath(crack, paint);
            paint.setXfermode(null);
            canvas.restoreToCount(saved);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private static final java.util.Map<View, Boolean> buttons = new java.util.WeakHashMap<>();
    private static final java.util.Map<android.view.Window, Boolean> guarded = new java.util.WeakHashMap<>();

    private static View heartOf(View view, int width, int depth) {
        if (view == null || depth > 8) return null;
        if (view instanceof ImageView && view.getWidth() > 0 && view.getWidth() < width * 0.8f && view.isShown()) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = heartOf(group.getChildAt(i), width, depth + 1);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void align(View slot, View icon) {
        View like = heartOf(slot, slot.getWidth(), 0);
        if (like == null) like = slot;
        if (like.getWidth() == 0 || icon.getWidth() == 0) return;
        int[] there = new int[2], here = new int[2];
        like.getLocationOnScreen(there);
        icon.getLocationOnScreen(here);
        float want = there[0] + like.getWidth() / 2f, has = here[0] - icon.getTranslationX() + icon.getWidth() / 2f;
        icon.setTranslationX(want - has);
    }

    private static void tapped(View box) {
        Object held = PlayerTools.post();
        if (held == null) held = VideoActions.downloadPost();
        if (held == null && box.getTag(POST) instanceof WeakReference) held = ((WeakReference<?>) box.getTag(POST)).get();
        View icon = box instanceof ViewGroup && ((ViewGroup) box).getChildCount() > 0 ? ((ViewGroup) box).getChildAt(0) : box;
        icon.animate().cancel();
        icon.setScaleX(0.7f);
        icon.setScaleY(0.7f);
        icon.animate().scaleX(1f).scaleY(1f).setDuration(320L).setInterpolator(Motion.OUT).start();
        box.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
        send(held);
        main.postDelayed(() -> skip(box), 220L);
    }

    private static float seenAlpha(View view) {
        float alpha = 1f;
        for (View one = view; one != null; one = one.getParent() instanceof View ? (View) one.getParent() : null) {
            if (one.getVisibility() != View.VISIBLE) return 0f;
            alpha *= one.getAlpha();
        }
        return alpha;
    }

    private static View topmost(View view, float x, float y) {
        if (view.getVisibility() != View.VISIBLE || view.getAlpha() < 0.05f) return null;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        if (x < at[0] || y < at[1] || x >= at[0] + view.getWidth() * view.getScaleX() || y >= at[1] + view.getHeight() * view.getScaleY()) return null;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            java.util.List<View> children = new java.util.ArrayList<>();
            for (int i = 0; i < group.getChildCount(); i++) children.add(group.getChildAt(i));
            java.util.Collections.reverse(children);
            java.util.Collections.sort(children, (a, b) -> Float.compare(b.getZ(), a.getZ()));
            for (View child : children) {
                View found = topmost(child, x, y);
                if (found != null) return found;
            }
        }
        android.graphics.drawable.Drawable back = view.getBackground();
        boolean painted = back != null && back.isVisible() && back.getAlpha() > 10
                && !(back instanceof android.graphics.drawable.ColorDrawable && (((android.graphics.drawable.ColorDrawable) back).getColor() >>> 24) < 10);
        boolean solid = view.getTag(BUTTON) != null || painted
                || view instanceof ImageView && ((ImageView) view).getDrawable() != null
                || view instanceof android.widget.TextView && ((android.widget.TextView) view).length() > 0
                || view instanceof android.view.TextureView || view instanceof android.view.SurfaceView;
        return solid ? view : null;
    }

    private static boolean reachable(View box, float x, float y) {
        if (seenAlpha(box) < 0.3f) return false;
        View top = topmost(box.getRootView(), x, y);
        for (View one = top; one != null; one = one.getParent() instanceof View ? (View) one.getParent() : null) {
            if (one == box) return true;
        }
        return false;
    }

    private static View under(float x, float y) {
        android.graphics.Rect seen = new android.graphics.Rect();
        synchronized (buttons) {
            for (View box : buttons.keySet()) {
                if (box == null || !box.isShown() || !box.getGlobalVisibleRect(seen)) continue;
                View icon = box instanceof ViewGroup && ((ViewGroup) box).getChildCount() > 0 ? ((ViewGroup) box).getChildAt(0) : box;
                int[] at = new int[2];
                icon.getLocationOnScreen(at);
                float pad = icon.getWidth() * 0.5f;
                if (x >= at[0] - pad && x < at[0] + icon.getWidth() + pad && y >= at[1] - pad && y < at[1] + icon.getHeight() + pad
                        && reachable(box, Math.max(at[0], Math.min(x, at[0] + icon.getWidth() - 1)), Math.max(at[1], Math.min(y, at[1] + icon.getHeight() - 1)))) return box;
            }
        }
        return null;
    }

    private static void guard(Context context) {
        android.app.Activity activity = null;
        for (int i = 0; i < 10 && context != null; i++) {
            if (context instanceof android.app.Activity) {
                activity = (android.app.Activity) context;
                break;
            }
            context = context instanceof android.content.ContextWrapper ? ((android.content.ContextWrapper) context).getBaseContext() : null;
        }
        if (activity == null) return;
        final android.view.Window window = activity.getWindow();
        final android.view.Window.Callback base = window == null ? null : window.getCallback();
        if (base == null) return;
        synchronized (guarded) {
            if (guarded.containsKey(window)) return;
            guarded.put(window, Boolean.TRUE);
        }
        final View[] armed = {null};
        final float[] down = new float[2];
        final int slop = android.view.ViewConfiguration.get(activity).getScaledTouchSlop();
        window.setCallback((android.view.Window.Callback) java.lang.reflect.Proxy.newProxyInstance(base.getClass().getClassLoader(),
                new Class<?>[]{android.view.Window.Callback.class}, (proxy, method, args) -> {
                    if (method.getName().equals("dispatchTouchEvent") && args != null && args.length == 1
                            && args[0] instanceof android.view.MotionEvent) {
                        android.view.MotionEvent e = (android.view.MotionEvent) args[0];
                        int action = e.getActionMasked();
                        if (action == android.view.MotionEvent.ACTION_DOWN) {
                            armed[0] = under(e.getRawX(), e.getRawY());
                            down[0] = e.getRawX();
                            down[1] = e.getRawY();
                            if (armed[0] != null) return true;
                        } else if (armed[0] != null) {
                            View box = armed[0];
                            if (action == android.view.MotionEvent.ACTION_UP) {
                                armed[0] = null;
                                if (Math.hypot(e.getRawX() - down[0], e.getRawY() - down[1]) <= slop * 2) tapped(box);
                                return true;
                            }
                            if (action == android.view.MotionEvent.ACTION_CANCEL) {
                                armed[0] = null;
                                return true;
                            }
                            if (action == android.view.MotionEvent.ACTION_MOVE
                                    && Math.hypot(e.getRawX() - down[0], e.getRawY() - down[1]) > slop * 2) {
                                armed[0] = null;
                                android.view.MotionEvent start = android.view.MotionEvent.obtain(e);
                                start.setAction(android.view.MotionEvent.ACTION_DOWN);
                                start.setLocation(down[0] - (e.getRawX() - e.getX()), down[1] - (e.getRawY() - e.getY()));
                                try {
                                    base.dispatchTouchEvent(start);
                                } finally {
                                    start.recycle();
                                }
                            } else {
                                return true;
                            }
                        }
                    }
                    try {
                        return method.invoke(base, args);
                    } catch (java.lang.reflect.InvocationTargetException error) {
                        throw error.getCause();
                    }
                }));
        HookStatus.bound("not interested", "tap");
    }

    private static Drawable picture(Context context) {
        try {
            android.content.res.Resources resources = context.getResources();
            String app = context.getPackageName();
            for (String type : new String[]{"raw", "drawable"}) {
                int id = resources.getIdentifier("icon_heart_broken_fill", type, app);
                if (id != 0) return resources.getDrawable(id, context.getTheme());
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void skip(View from) {
        for (View view = from; view != null; view = view.getParent() instanceof View ? (View) view.getParent() : null) {
            if (!view.getClass().getName().endsWith("ViewPager") || !view.canScrollVertically(1)) continue;
            if (view.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null)) {
                HookStatus.bound("not interested", "next video");
                return;
            }
            long now = android.os.SystemClock.uptimeMillis();
            boolean moved = view.dispatchKeyEvent(new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_DOWN, 0));
            view.dispatchKeyEvent(new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN, 0));
            if (moved) HookStatus.bound("not interested", "next video");
            else HookStatus.missing("not interested", "next video", view.getClass().getName() + " would not scroll");
            return;
        }
        HookStatus.missing("not interested", "next video", "no pager above the button");
    }

    static void send(final Object post) {
        final String id = NativeRead.aid(post);
        if (id == null || id.equals(lastSent)) return;
        lastSent = id;
        new Thread(() -> {
            boolean done = false;
            try {
                Object request = NativeRead.get(post, "getRequestId");
                Method call = api().getMethod(BuildInfo.DISLIKE_CALL, String.class, String.class);
                Object answer = call.invoke(service(), id, request instanceof String ? request : "");
                done = accepted(first(answer));
                if (done) HookStatus.bound("not interested", "request");
                else HookStatus.missing("not interested", "request", "TikTok did not accept it");
            } catch (Throwable error) {
                HookStatus.failed("not interested", "request", error instanceof java.lang.reflect.InvocationTargetException && error.getCause() != null ? error.getCause() : error);
            }
            if (!done) {
                lastSent = null;
                main.post(() -> Screen.say(Local.of("TikTok не принял «Не интересно»")));
            }
        }, "kitsunet-dislike").start();
    }

    private static Class<?> api() throws ClassNotFoundException {
        return Class.forName(BuildInfo.DISLIKE_API);
    }

    private static Object service() throws Exception {
        Object made = service;
        if (made != null) return made;
        Class<?> manager = Class.forName("com.ss.android.ugc.aweme.framework.services.ServiceManager");
        Object services = manager.getMethod("get").invoke(null);
        Class<?> factoryType = Class.forName("com.bytedance.ies.ugc.aweme.network.IRetrofitFactory");
        Object factory = manager.getMethod("getService", Class.class).invoke(services, factoryType);
        Object builder = factoryType.getMethod("createBuilder", String.class).invoke(factory, host());
        Object retrofit = builder.getClass().getMethod("build").invoke(builder);
        made = retrofit.getClass().getMethod("create", Class.class).invoke(retrofit, api());
        service = made;
        return made;
    }

    private static String host() throws Exception {
        for (Field field : Class.forName("com.ss.android.ugc.aweme.app.api.Api").getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != String.class) continue;
            field.setAccessible(true);
            Object value = field.get(null);
            if (value instanceof String && ((String) value).startsWith("https://") && ((String) value).indexOf('/', 8) < 0) return (String) value;
        }
        throw new IllegalStateException("no API host in Api");
    }

    private static Object first(Object stream) throws Exception {
        if (stream == null) return null;
        Class<?> base = stream.getClass();
        while (base.getSuperclass() != null && base.getSuperclass() != Object.class) base = base.getSuperclass();
        for (Method method : base.getDeclaredMethods()) {
            int flags = method.getModifiers();
            if (method.getParameterTypes().length != 0 || method.getReturnType() != Object.class
                    || Modifier.isStatic(flags) || !Modifier.isPublic(flags) || Modifier.isAbstract(flags)) continue;
            return method.invoke(stream);
        }
        throw new IllegalStateException("no blocking read on " + base.getName());
    }

    private static boolean accepted(Object body) {
        if (body == null) return false;
        Object status = NativeRead.get(body, "getStatusCode");
        if (!(status instanceof Number)) {
            try {
                Field field = findField(body.getClass(), "status_code");
                if (field != null) {
                    field.setAccessible(true);
                    status = field.get(body);
                }
            } catch (Throwable ignored) {
            }
        }
        return !(status instanceof Number) || ((Number) status).intValue() == 0;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> one = type; one != null && one != Object.class; one = one.getSuperclass()) {
            try {
                return one.getDeclaredField(name);
            } catch (NoSuchFieldException next) {
            }
        }
        return null;
    }
}
