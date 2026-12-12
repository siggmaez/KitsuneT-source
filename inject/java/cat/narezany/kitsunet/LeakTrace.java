package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import java.lang.ref.Reference;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class LeakTrace {
    private LeakTrace() {}

    private static final int MOST_OBJECTS = 150_000;
    private static final int MOST_DEPTH = 14;
    private static final int MOST_PATHS = 12;
    private static final long PAUSE = 180_000L;

    private static volatile org.json.JSONObject last;
    private static volatile long lastRun;
    private static volatile boolean running;
    private static List<Class<?>> classes;

    static org.json.JSONObject report() {
        return last;
    }

    static void maybe(final int alive) {
        if (alive < 3 || running) return;
        long now = SystemClock.uptimeMillis();
        if (lastRun != 0 && now - lastRun < PAUSE) return;
        running = true;
        lastRun = now;
        Net.away("leak trace", () -> {
            try {
                SystemClock.sleep(8000);
                Runtime.getRuntime().gc();
                SystemClock.sleep(1500);
                Runtime.getRuntime().gc();
                run();
            } catch (Throwable error) {
                Diary.note("leak trace: " + error);
            } finally {
                running = false;
            }
        });
    }

    private static void run() throws Exception {
        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        if (used > runtime.maxMemory() * 3 / 4) {
            last = new org.json.JSONObject().put("skipped", "heap " + (used >> 20) + " MB");
            return;
        }
        IdentityHashMap<Activity, Boolean> leaked = new IdentityHashMap<>();
        for (Activity one : LeakWatch.leaked()) leaked.put(one, Boolean.TRUE);
        if (leaked.isEmpty()) return;
        long started = SystemClock.uptimeMillis();

        IdentityHashMap<Object, Object[]> seen = new IdentityHashMap<>();
        ArrayDeque<Object[]> queue = new ArrayDeque<>();
        for (Class<?> type : modClasses()) {
            Field[] fields;
            try {
                fields = type.getDeclaredFields();
            } catch (Throwable ignored) {
                continue;
            }
            for (Field field : fields) {
                if (!Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(null);
                    if (value == null || seen.containsKey(value)) continue;
                    String label = type.getName().substring(type.getName().lastIndexOf('.') + 1) + "." + field.getName();
                    seen.put(value, new Object[]{null, label});
                    queue.add(new Object[]{value, 0});
                } catch (Throwable ignored) {
                }
            }
        }

        TreeMap<String, Integer> paths = new TreeMap<>();
        int found = 0;
        while (!queue.isEmpty() && seen.size() < MOST_OBJECTS) {
            Object[] next = queue.poll();
            Object object = next[0];
            int depth = (Integer) next[1];
            Activity hit = owner(object, leaked);
            if (hit != null) {
                String path = path(seen, object) + " -> " + hit.getClass().getSimpleName();
                Integer had = paths.get(path);
                paths.put(path, had == null ? 1 : had + 1);
                found++;
                continue;
            }
            if (depth >= MOST_DEPTH || object instanceof Context || object instanceof View) continue;
            for (Object[] child : children(object)) {
                Object value = child[0];
                if (value == null || seen.containsKey(value) || skip(value)) continue;
                seen.put(value, new Object[]{object, child[1]});
                queue.add(new Object[]{value, depth + 1});
            }
        }

        org.json.JSONObject out = new org.json.JSONObject();
        out.put("leaked", leaked.size()).put("walked", seen.size()).put("ms", SystemClock.uptimeMillis() - started).put("hits", found);
        org.json.JSONArray list = new org.json.JSONArray();
        int n = 0;
        for (Map.Entry<String, Integer> entry : paths.entrySet()) {
            if (n++ >= MOST_PATHS) break;
            String line = entry.getValue() + "x " + entry.getKey();
            list.put(line.length() > 700 ? line.substring(0, 700) : line);
        }
        out.put("paths", list);
        out.put("queue", queue());
        last = out;
        Diary.note("leak trace: " + out);
        if (Version.TEST) android.util.Log.i("KitsuneT", "leak trace: " + out);
    }

    private static Activity owner(Object object, IdentityHashMap<Activity, Boolean> leaked) {
        Context context = null;
        if (object instanceof Activity) {
            return leaked.containsKey(object) ? (Activity) object : null;
        }
        if (object instanceof View) context = ((View) object).getContext();
        else if (object instanceof ContextWrapper) context = ((ContextWrapper) object).getBaseContext();
        for (int i = 0; i < 6 && context != null; i++) {
            if (context instanceof Activity) return leaked.containsKey(context) ? (Activity) context : null;
            context = context instanceof ContextWrapper ? ((ContextWrapper) context).getBaseContext() : null;
        }
        return null;
    }

    private static boolean skip(Object value) {
        Class<?> type = value.getClass();
        return value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Class || value instanceof Reference || value instanceof Thread
                || value instanceof ClassLoader || type.isEnum()
                || (type.isArray() && type.getComponentType().isPrimitive());
    }

    private static List<Object[]> children(Object object) {
        List<Object[]> out = new ArrayList<>();
        try {
            Class<?> type = object.getClass();
            if (type.isArray()) {
                int length = Array.getLength(object);
                for (int i = 0; i < length && i < 5000; i++) out.add(new Object[]{Array.get(object, i), "[" + i + "]"});
                return out;
            }
            Object inner = wrapped(object);
            if (inner != null) {
                out.add(new Object[]{inner, "{wrapped}"});
                return out;
            }
            if (object instanceof java.util.WeakHashMap) {
                for (Object value : new ArrayList<>(((Map<?, ?>) object).values())) out.add(new Object[]{value, "{weak key, value}"});
                return out;
            }
            if (object instanceof Map) {
                for (Map.Entry<?, ?> entry : new ArrayList<>(((Map<?, ?>) object).entrySet())) {
                    out.add(new Object[]{entry.getKey(), "{key}"});
                    out.add(new Object[]{entry.getValue(), "{value}"});
                }
                return out;
            }
            if (object instanceof Collection) {
                if (type.getName().equals("java.util.Collections$SetFromMap")) return out;
                for (Object value : new ArrayList<>((Collection<?>) object)) out.add(new Object[]{value, "{item}"});
                return out;
            }
            if (type.getClassLoader() == null || type.getClassLoader() == Object.class.getClassLoader()
                    || type.getName().startsWith("java.") || type.getName().startsWith("android.")) return out;
            for (Class<?> at = type; at != null && at != Object.class; at = at.getSuperclass()) {
                if (at.getClassLoader() == null || at.getName().startsWith("java.") || at.getName().startsWith("android.")) break;
                for (Field field : at.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                    try {
                        field.setAccessible(true);
                        out.add(new Object[]{field.get(object), at.getSimpleName() + "." + field.getName()});
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static Object wrapped(Object object) {
        String name = object.getClass().getName();
        if (!name.startsWith("java.util.Collections$")) return null;
        for (String field : new String[]{"m", "c", "s"}) {
            try {
                Field at = object.getClass().getDeclaredField(field);
                at.setAccessible(true);
                Object inside = at.get(object);
                if (inside != null) return inside;
            } catch (Throwable ignored) {
            }
            try {
                for (Class<?> up = object.getClass().getSuperclass(); up != null && up != Object.class; up = up.getSuperclass()) {
                    Field at = up.getDeclaredField(field);
                    at.setAccessible(true);
                    Object inside = at.get(object);
                    if (inside != null) return inside;
                }
            } catch (Throwable ignored) {
            }
        }
        if (name.contains("Synchronized") || name.contains("Unmodifiable")) return UNKNOWN;
        return null;
    }

    private static final Object UNKNOWN = new Object();

    private static String path(IdentityHashMap<Object, Object[]> seen, Object object) {
        ArrayList<String> steps = new ArrayList<>();
        Object at = object;
        for (int i = 0; i < 40 && at != null; i++) {
            Object[] link = seen.get(at);
            if (link == null) break;
            steps.add((String) link[1] + (link[0] == null ? "" : "(" + at.getClass().getSimpleName() + ")"));
            at = link[0];
        }
        StringBuilder out = new StringBuilder();
        for (int i = steps.size() - 1; i >= 0; i--) {
            if (out.length() > 0) out.append(" -> ");
            out.append(steps.get(i));
        }
        return out.toString();
    }

    static synchronized List<Class<?>> modClasses() {
        if (classes != null) return classes;
        List<Class<?>> found = new ArrayList<>();
        try {
            Context context = Kitsune.context();
            ClassLoader loader = LeakTrace.class.getClassLoader();
            @SuppressWarnings("deprecation")
            dalvik.system.DexFile dex = new dalvik.system.DexFile(context.getPackageCodePath());
            for (Enumeration<String> names = dex.entries(); names.hasMoreElements(); ) {
                String name = names.nextElement();
                if (!name.startsWith("cat.narezany.")) continue;
                try {
                    found.add(Class.forName(name, false, loader));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable error) {
            Diary.note("leak trace classes: " + error);
        }
        classes = found;
        return found;
    }

    private static org.json.JSONObject queue() {
        final TreeMap<String, Integer> kinds = new TreeMap<>();
        final int[] total = {0};
        try {
            Looper.getMainLooper().dump(line -> {
                total[0]++;
                int at = line.indexOf("callback=");
                if (at < 0) return;
                int end = line.indexOf(' ', at);
                String callback = line.substring(at + 9, end < 0 ? line.length() : end);
                int dollar = callback.indexOf('$');
                String key = dollar > 0 ? callback.substring(0, callback.indexOf('@') > 0 ? callback.indexOf('@') : callback.length()) : callback;
                key = key.replaceAll("@[0-9a-f]+$", "");
                Integer had = kinds.get(key);
                kinds.put(key, had == null ? 1 : had + 1);
            }, "");
        } catch (Throwable ignored) {
        }
        org.json.JSONObject out = new org.json.JSONObject();
        try {
            out.put("lines", total[0]);
            int n = 0;
            for (Map.Entry<String, Integer> entry : kinds.entrySet()) {
                if (entry.getValue() < 3 && !entry.getKey().startsWith("cat.narezany")) continue;
                if (n++ >= 20) break;
                out.put(entry.getKey(), entry.getValue());
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
