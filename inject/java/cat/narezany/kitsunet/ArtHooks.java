package cat.narezany.kitsunet;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import com.bytedance.tux.icon.TuxIconView;

import java.lang.reflect.Member;


final class ArtHooks {
    private static volatile boolean installed;
    static volatile String state = "off";
    private static final ThreadLocal<boolean[]> INSIDE = new ThreadLocal<boolean[]>() {
        @Override
        protected boolean[] initialValue() {
            return new boolean[1];
        }
    };

    interface Handler {
        void run(Object self, Object[] args) throws Throwable;
    }

    interface Answer {
        Object run(Object self, Object[] args) throws Throwable;
    }

    private ArtHooks() {
    }

    static boolean[] inside() {
        return INSIDE.get();
    }

    private static volatile boolean waiting;

    static void install(Context context) {
        if (installed) return;
        int started = Lsp.init();
        if (Lsp.later(started)) {
            state = "waiting: " + started;
            if (waiting) return;
            waiting = true;
            Context app = context.getApplicationContext();
            if (app instanceof android.app.Application) {
                ((android.app.Application) app).registerActivityLifecycleCallbacks(new Retry((android.app.Application) app));
            }
            return;
        }
        installed = true;
        StringBuilder done = new StringBuilder();
        if (started != 1) {
            state = "failed: " + started;
            Diary.note("art hooks failed: " + started);
            return;
        }
        hookText(done);
        route(done, "setTextColor", method(TextView.class, "setTextColor", int.class),
                (self, args) -> Accent.setTextColor((TextView) self, (Integer) args[0]));
        route(done, "setBackgroundColor", method(View.class, "setBackgroundColor", int.class),
                (self, args) -> Accent.setBackgroundColor((View) self, (Integer) args[0]));
        route(done, "setTextColorRes", method(named("com.bytedance.tux.input.TuxTextView"), "setTextColorRes", int.class),
                (self, args) -> Accent.setTextColorRes((TextView) self, (Integer) args[0]));
        route(done, "setTintColor", method(TuxIconView.class, "setTintColor", int.class),
                (self, args) -> Accent.setTintColor((TuxIconView) self, (Integer) args[0]));
        route(done, "setTintColorRes", method(TuxIconView.class, "setTintColorRes", int.class),
                (self, args) -> Accent.setTintColorRes((TuxIconView) self, (Integer) args[0]));
        route(done, "setBackgroundResource", method(View.class, "setBackgroundResource", int.class),
                (self, args) -> Accent.setBackgroundResource((View) self, (Integer) args[0]));
        route(done, "GradientDrawable.setColor", method(GradientDrawable.class, "setColor", int.class),
                (self, args) -> Accent.setColor((GradientDrawable) self, (Integer) args[0]));
        answer(done, "getDrawable", method(Context.class, "getDrawable", int.class),
                (self, args) -> Accent.getDrawable((Context) self, (Integer) args[0]));
        state = "on: " + done;
        Diary.note("art hooks " + state);
    }

    private static final class Retry implements android.app.Application.ActivityLifecycleCallbacks {
        private final android.app.Application app;

        Retry(android.app.Application app) {
            this.app = app;
        }

        @Override
        public void onActivityPreCreated(android.app.Activity activity, android.os.Bundle saved) {
            install(activity);
            if (installed) app.unregisterActivityLifecycleCallbacks(this);
        }

        @Override
        public void onActivityCreated(android.app.Activity activity, android.os.Bundle saved) {
            install(activity);
            if (installed) app.unregisterActivityLifecycleCallbacks(this);
        }

        @Override
        public void onActivityStarted(android.app.Activity activity) {
        }

        @Override
        public void onActivityResumed(android.app.Activity activity) {
        }

        @Override
        public void onActivityPaused(android.app.Activity activity) {
        }

        @Override
        public void onActivityStopped(android.app.Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(android.app.Activity activity, android.os.Bundle state) {
        }

        @Override
        public void onActivityDestroyed(android.app.Activity activity) {
        }
    }

    private static Class<?> named(String name) {
        try {
            return Class.forName(name, false, ArtHooks.class.getClassLoader());
        } catch (Throwable error) {
            return null;
        }
    }

    private static Member method(Class<?> owner, String name, Class<?>... types) {
        if (owner == null) return null;
        try {
            return owner.getDeclaredMethod(name, types);
        } catch (Throwable error) {
            Diary.note("art no " + owner.getSimpleName() + "." + name + ": " + error);
            return null;
        }
    }

    private static final ThreadLocal<boolean[]> SHORT = new ThreadLocal<boolean[]>() {
        @Override
        protected boolean[] initialValue() {
            return new boolean[1];
        }
    };

    private static final Class<?> TUX_TEXT = named("com.bytedance.tux.input.TuxTextView");

    private static boolean patchedInDex(Object view) {
        return TUX_TEXT != null && TUX_TEXT.isInstance(view);
    }

    private static void hookShortText(StringBuilder done) {
        Member member = method(TextView.class, "setText", CharSequence.class);
        if (member == null) return;
        try {
            hooked(member, new Lsp.Callback() {
                @Override
                void beforeCall(Lsp.Frame frame) {
                    if (INSIDE.get()[0] || SHORT.get()[0] || patchedInDex(frame.thisObject)) return;
                    boolean[] busy = SHORT.get();
                    busy[0] = true;
                    try {
                        TextView view = (TextView) frame.thisObject;
                        Object[] pair = {frame.args[0], TextView.BufferType.NORMAL};
                        Badge.art(view, pair);
                        if (pair[1] == TextView.BufferType.SPANNABLE) {
                            view.setText((CharSequence) pair[0], TextView.BufferType.SPANNABLE);
                            frame.setResult(null);
                        } else {
                            frame.args[0] = pair[0];
                        }
                    } catch (Throwable error) {
                        Diary.note("art setText1: " + error);
                    } finally {
                        busy[0] = false;
                    }
                }
            });
            done.append("setText1 ");
        } catch (Throwable error) {
            Diary.note("art setText1 hook: " + error);
        }
    }

    private static void hookText(StringBuilder done) {
        hookShortText(done);
        Member member = method(TextView.class, "setText", CharSequence.class, TextView.BufferType.class);
        if (member == null) return;
        try {
            hooked(member, new Lsp.Callback() {
                @Override
                void beforeCall(Lsp.Frame frame) {
                    if (INSIDE.get()[0] || SHORT.get()[0] || patchedInDex(frame.thisObject)) return;
                    try {
                        Badge.art((TextView) frame.thisObject, frame.args);
                    } catch (Throwable error) {
                        Diary.note("art setText: " + error);
                    }
                }
            });
            done.append("setText ");
        } catch (Throwable error) {
            Diary.note("art setText hook: " + error);
        }
    }

    private static void hooked(Member member, Lsp.Callback callback) {
        if (!Lsp.hook(member, callback)) throw new IllegalStateException("not hooked");
    }

    private static void answer(StringBuilder done, String label, Member member, Answer answer) {
        if (member == null) return;
        try {
            hooked(member, new Lsp.Callback() {
                @Override
                void beforeCall(Lsp.Frame frame) {
                    boolean[] inside = INSIDE.get();
                    if (inside[0]) return;
                    inside[0] = true;
                    try {
                        frame.setResult(answer.run(frame.thisObject, frame.args));
                    } catch (Throwable error) {
                        frame.resetResult();
                        Diary.note("art " + label + ": " + error);
                    } finally {
                        inside[0] = false;
                    }
                }
            });
            done.append(label).append(' ');
        } catch (Throwable error) {
            Diary.note("art " + label + " hook: " + error);
        }
    }

    private static void route(StringBuilder done, String label, Member member, Handler handler) {
        if (member == null) return;
        try {
            hooked(member, new Lsp.Callback() {
                @Override
                void beforeCall(Lsp.Frame frame) {
                    boolean[] inside = INSIDE.get();
                    if (inside[0]) return;
                    inside[0] = true;
                    try {
                        handler.run(frame.thisObject, frame.args);
                        frame.setResult(null);
                    } catch (Throwable error) {
                        Diary.note("art " + label + ": " + error);
                    } finally {
                        inside[0] = false;
                    }
                }
            });
            done.append(label).append(' ');
        } catch (Throwable error) {
            Diary.note("art " + label + " hook: " + error);
        }
    }
}
