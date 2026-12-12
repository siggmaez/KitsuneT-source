package cat.narezany.kitsunet;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class NativeComment {
    private NativeComment() {}

    private static final String SERVICE = "com.ss.android.ugc.now.interaction.api.InteractionApiService";

    private static Object service() throws Exception {
        Class<?> type = Class.forName(SERVICE);
        for (Field field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != type) continue;
            field.setAccessible(true);
            Object found = field.get(null);
            if (found != null) return found;
        }
        return type.getConstructor().newInstance();
    }

    static boolean available() {
        try {
            Class<?> type = Class.forName(SERVICE);
            type.getMethod("publishComment", String.class, String.class, String.class, String.class, String.class, int.class);
            return remover(type) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Method remover(Class<?> type) {
        for (Method method : type.getMethods()) {
            Class<?>[] takes = method.getParameterTypes();
            if (takes.length == 1 && takes[0] == String.class && !method.getName().equals("publishComment")
                    && !method.getReturnType().isPrimitive() && method.getReturnType() != String.class
                    && method.getDeclaringClass() == type) return method;
        }
        return null;
    }

    private static Object first(Object observable) throws Exception {
        if (observable == null) throw new IllegalStateException("no request");
        for (String name : new String[] {"LIZLLL", "blockingFirst"}) {
            try {
                Method wait = observable.getClass().getMethod(name);
                if (wait.getReturnType() == Object.class) return wait.invoke(observable);
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new IllegalStateException("no way to wait on the request");
    }

    static String publish(String aweme, String text) throws Exception {
        Object api = service();
        Method send = api.getClass().getMethod("publishComment", String.class, String.class, String.class, String.class, String.class, int.class);
        Object response = first(send.invoke(api, aweme, text, "[]", null, null, 1));
        Object code = NativeRead.get(response, "getStatusCode");
        if (code instanceof Number && ((Number) code).longValue() != 0)
            throw new IllegalStateException("tiktok said " + code);
        Field held = response.getClass().getField("comment");
        Object comment = held.get(response);
        Object cid = comment == null ? null : comment.getClass().getMethod("getCid").invoke(comment);
        if (!(cid instanceof String) || ((String) cid).length() == 0) throw new IllegalStateException("no comment id");
        return (String) cid;
    }

    static void delete(String cid) throws Exception {
        Object api = service();
        Method remove = remover(api.getClass());
        if (remove == null) throw new IllegalStateException("no delete");
        first(remove.invoke(api, cid));
    }
}
