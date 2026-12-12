package cat.narezany.kitsunet;

import android.os.SystemClock;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class HeapCount {
    private HeapCount() {}

    private static final long EVERY = 60_000L;
    private static final long FIRST = 180_000L;
    private static final long PAUSE = 120_000L;
    private static final String[] NAMED = {
            "java.lang.String", "java.lang.Object", "java.util.HashMap$Node", "java.util.LinkedHashMap$LinkedHashMapEntry",
            "java.util.ArrayList", "java.util.HashMap", "java.util.concurrent.ConcurrentHashMap$Node",
            "java.lang.ref.WeakReference", "java.lang.ref.FinalizerReference", "android.os.Message",
            "android.graphics.Bitmap", "android.view.View", "android.widget.TextView", "android.text.SpannableStringBuilder",
            "android.text.SpannableString", "android.text.style.ImageSpan", "android.graphics.drawable.BitmapDrawable",
            "android.graphics.Paint", "org.json.JSONObject", "org.json.JSONArray", "java.lang.Thread",
            "X.03do", "kotlinx.coroutines.DispatchedTask", "kotlinx.coroutines.JobSupport",
            "kotlinx.coroutines.internal.LockFreeLinkedListNode", "com.ss.android.ugc.aweme.feed.model.Aweme",
            "com.ss.android.ugc.aweme.profile.model.User", "com.ss.android.ugc.aweme.comment.model.Comment",
    };
    private static final Class<?>[] ARRAYS = {byte[].class, char[].class, int[].class, long[].class, Object[].class, short[].class, float[].class};

    private static volatile org.json.JSONObject last;
    private static volatile org.json.JSONObject baseline;
    private static volatile boolean started;
    private static long lastRun;
    private static Method counter;
    private static String failure;
    private static Class<?>[] classes;

    static org.json.JSONObject report() {
        org.json.JSONObject now = last;
        org.json.JSONObject first = baseline;
        if (now == null || first == null || now == first) return now;
        try {
            return new org.json.JSONObject().put("first", first).put("last", now);
        } catch (Throwable ignored) {
            return now;
        }
    }

    static void start() {
        if (started) return;
        started = true;
        Thread thread = new Thread(() -> {
            SystemClock.sleep(FIRST - EVERY);
            while (true) {
                SystemClock.sleep(EVERY);
                try {
                    if (Watch.here() == null) continue;
                    Runtime runtime = Runtime.getRuntime();
                    long used = runtime.totalMemory() - runtime.freeMemory();
                    long now = SystemClock.uptimeMillis();
                    if (lastRun == 0 && baseline == null) {
                        lastRun = now;
                        count(used);
                        baseline = last;
                        continue;
                    }
                    if (used < runtime.maxMemory() * 6 / 10) continue;
                    if (lastRun != 0 && now - lastRun < PAUSE) continue;
                    lastRun = now;
                    count(used);
                } catch (Throwable error) {
                    Diary.note("heap count: " + error);
                }
            }
        }, "kitsunet-heap-count");
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.setDaemon(true);
        thread.start();
    }

    private static Method counter() {
        if (counter != null || failure != null) return counter;
        try {
            Class<?> debug = Class.forName("dalvik.system.VMDebug");
            try {
                counter = debug.getDeclaredMethod("countInstancesOfClasses", Class[].class, boolean.class);
            } catch (Throwable direct) {
                Method lookup = Class.class.getDeclaredMethod("getDeclaredMethod", String.class, Class[].class);
                counter = (Method) lookup.invoke(debug, "countInstancesOfClasses", new Class<?>[]{Class[].class, boolean.class});
            }
            counter.setAccessible(true);
        } catch (Throwable error) {
            failure = String.valueOf(error);
        }
        return counter;
    }

    private static synchronized Class<?>[] classes() {
        if (classes != null) return classes;
        List<Class<?>> found = new ArrayList<>(Arrays.asList(ARRAYS));
        ClassLoader loader = HeapCount.class.getClassLoader();
        for (String name : NAMED) {
            try {
                found.add(Class.forName(name, false, loader));
            } catch (Throwable ignored) {
            }
        }
        found.addAll(LeakTrace.modClasses());
        classes = found.toArray(new Class<?>[0]);
        return classes;
    }

    private static void count(long used) throws Exception {
        org.json.JSONObject out = new org.json.JSONObject();
        out.put("heapMb", used >> 20).put("uptimeS", SystemClock.uptimeMillis() / 1000);
        Method method = counter();
        if (method == null) {
            out.put("error", failure);
            last = out;
            return;
        }
        Class<?>[] types = classes();
        long started = SystemClock.uptimeMillis();
        long[] counts = (long[]) method.invoke(null, types, false);
        out.put("ms", SystemClock.uptimeMillis() - started);
        Integer[] order = new Integer[types.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Long.compare(counts[b], counts[a]));
        org.json.JSONObject top = new org.json.JSONObject();
        int shown = 0;
        for (Integer i : order) {
            if (counts[i] <= 0) break;
            boolean named = i < ARRAYS.length + NAMED.length;
            if (!named && counts[i] < 50) continue;
            if (shown++ >= 45) break;
            String name = types[i].isArray() ? types[i].getComponentType().getName() + "[]" : types[i].getName();
            top.put(name.replace("cat.narezany.kitsunet.", "m."), counts[i]);
        }
        out.put("counts", top);
        last = out;
        Diary.note("heap count: " + out);
        if (Version.TEST) android.util.Log.i("KitsuneT", "heap count: " + out);
    }
}
