package cat.narezany.kitsunet;

import android.app.Activity;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

public final class CommentSend {
    private CommentSend() {}

    private static volatile WeakReference<Object> publishing = new WeakReference<>(null);

    public static void publishing(Object viewModel) {
        publishing = new WeakReference<>(viewModel);
    }

    public static Object screen(Object top) {
        if (top != null) {
            HookStatus.bound("comment send", "screen");
            return top;
        }
        Object panel = panelScreen(publishing.get());
        if (!fragmentActivity(panel)) panel = AppLock.lastResumed();
        if (!fragmentActivity(panel)) panel = null;
        if (panel != null) {
            HookStatus.bound("comment send", "rescued");
            Diary.note("comment send: TikTok had no screen for the send check, used " + panel.getClass().getSimpleName());
        } else {
            HookStatus.missing("comment send", "rescued", "no screen to hand over");
        }
        return panel;
    }

    private static boolean fragmentActivity(Object screen) {
        if (!(screen instanceof Activity)) return false;
        try {
            screen.getClass().getMethod("getSupportFragmentManager");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object panelScreen(Object viewModel) {
        if (viewModel == null) return null;
        try {
            for (Class<?> type = viewModel.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || !fragment(field.getType())) continue;
                    field.setAccessible(true);
                    Object held = field.get(viewModel);
                    if (held == null) continue;
                    Object screen = held.getClass().getMethod("getActivity").invoke(held);
                    if (screen instanceof Activity) return screen;
                }
            }
        } catch (Throwable error) {
            HookStatus.failed("comment send", "panel screen", error);
        }
        return null;
    }

    private static boolean fragment(Class<?> type) {
        for (Class<?> one = type; one != null; one = one.getSuperclass()) {
            if (one.getName().equals("androidx.fragment.app.Fragment")) return true;
        }
        return false;
    }
}
