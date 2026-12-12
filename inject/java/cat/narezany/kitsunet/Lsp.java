package cat.narezany.kitsunet;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class Lsp {
    private static volatile int state;

    private Lsp() {
    }

    private static native int start();

    private static native Method hook(Member target, Object hooker, Method callback);

    static native boolean unhook(Member target);

    static native boolean deoptimize(Member method);

    private static boolean loaded;

    static synchronized int init() {
        if (state == 1 || state == -9 || state == -3 || state == -2 || state == -5) return state;
        try {
            if (!loaded) {
                System.loadLibrary("margyhook");
                loaded = true;
            }
            state = start();
        } catch (Throwable error) {
            Diary.note("lsplant: " + error);
            state = -9;
        }
        return state;
    }

    static boolean later(int code) {
        return code == -1 || code == -4;
    }

    static boolean ready() {
        return state == 1;
    }

    static final class Frame {
        Object thisObject;
        Object[] args;
        private Object result;
        private Throwable error;
        private boolean decided;

        void setResult(Object value) {
            result = value;
            error = null;
            decided = true;
        }

        void resetResult() {
            result = null;
            error = null;
            decided = false;
        }

        Object getResult() {
            return result;
        }
    }

    abstract static class Callback {
        void beforeCall(Frame frame) throws Throwable {
        }

        void afterCall(Frame frame) throws Throwable {
        }
    }

    public static final class Hooker {
        private final Callback callback;
        private final boolean isStatic;
        private volatile Method backup;

        Hooker(Callback callback, boolean isStatic) {
            this.callback = callback;
            this.isStatic = isStatic;
        }

        public Object callback(Object[] all) throws Throwable {
            Frame frame = new Frame();
            int from = isStatic ? 0 : 1;
            frame.thisObject = isStatic ? null : all[0];
            Object[] args = new Object[all.length - from];
            System.arraycopy(all, from, args, 0, args.length);
            frame.args = args;
            try {
                callback.beforeCall(frame);
            } catch (Throwable error) {
                Diary.note("lsplant before: " + error);
                frame.resetResult();
            }
            if (!frame.decided) {
                Method original = backup;
                while (original == null) {
                    Thread.yield();
                    original = backup;
                }
                try {
                    frame.result = original.invoke(frame.thisObject, frame.args);
                } catch (InvocationTargetException thrown) {
                    frame.error = thrown.getCause();
                }
            }
            try {
                callback.afterCall(frame);
            } catch (Throwable error) {
                Diary.note("lsplant after: " + error);
            }
            if (frame.error != null) throw frame.error;
            return frame.result;
        }
    }

    private static volatile Method entry;

    static boolean hook(Member target, Callback callback) {
        if (target == null || !ready()) return false;
        try {
            Method call = entry;
            if (call == null) {
                call = Hooker.class.getDeclaredMethod("callback", Object[].class);
                entry = call;
            }
            Hooker hooker = new Hooker(callback, Modifier.isStatic(target.getModifiers()));
            Method backup = hook(target, hooker, call);
            if (backup == null) return false;
            backup.setAccessible(true);
            hooker.backup = backup;
            return true;
        } catch (Throwable error) {
            Diary.note("lsplant hook " + target.getName() + ": " + error);
            return false;
        }
    }
}
