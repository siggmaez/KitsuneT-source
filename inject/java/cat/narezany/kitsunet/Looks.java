package cat.narezany.kitsunet;

import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * The gradient on a supporter's name.
 *
 * It comes from the server with the badges, and is only ever shown for an
 * account that still holds the supporter badge: the server drops it from the
 * list the moment the badge goes.
 *
 * A name carries its gradient the same way it carries a badge, as one
 * invisible character. The view that draws a name never sees whose it is, so
 * the character is the answer: it stands for a place in this run's table.
 * Names are stripped of private-use characters before the mod adds its own,
 * so pasting somebody else's into your name does nothing.
 */
public final class Looks {

    /** As many gradients as can be on screen at once, by a wide margin. */
    static final int MOST = 64;

    private Looks() {}

    private static volatile Map<String, int[]> gradients = new HashMap<String, int[]>();

    /** index in this run's table -> uid */
    private static final String[] slots = new String[MOST];
    private static int taken;

    // ------------------------------------------------------------- the data

    static void learn(JSONObject root) {
        try {
            Map<String, int[]> painted = new HashMap<String, int[]>();
            JSONObject said = root.optJSONObject("gradients");
            if (said != null) {
                java.util.Iterator<String> keys = said.keys();
                while (keys.hasNext()) {
                    String uid = keys.next();
                    JSONArray list = said.optJSONArray(uid);
                    if (list == null || list.length() < 2) continue;
                    int[] colours = new int[list.length()];
                    boolean fine = true;
                    for (int i = 0; i < colours.length; i++) {
                        colours[i] = colour(list.optString(i, ""));
                        if (colours[i] == 0) fine = false;
                    }
                    if (fine) painted.put(uid, colours);
                }
            }
            gradients = painted;
        } catch (Throwable error) {
            Diary.note("looks: " + error);
        }
    }

    private static int colour(String hex) {
        try {
            if (hex == null || hex.length() != 6) return 0;
            return 0xFF000000 | Integer.parseInt(hex, 16);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static int[] of(String uid) {
        if (uid == null) return null;
        refresh();
        int[] ours = saved.get(uid);
        return ours != null ? ours : gradients.get(uid);
    }

    // ------------------------------------------------ KitsuneT's own gradients

    /** How a gradient moves. */
    public static final int STILL = 0, FLOW = 1, PULSE = 2, WAVE = 3;

    private static volatile Map<String, int[]> saved = new HashMap<String, int[]>();
    /** By the very array a name is painted with, so no other painter has to know about modes. */
    private static final Map<int[], Integer> modes =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<int[], Integer>());
    private static long asked;

    public static int modeOf(int[] colours) {
        Integer mode = colours == null ? null : modes.get(colours);
        return mode == null ? STILL : mode;
    }

    /** At most once in a minute and a half, in the background. */
    static synchronized void refresh() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (asked != 0 && now - asked < 90_000) return;
        asked = now;
        Net.away("looks: gradients", new Runnable() {
            @Override
            public void run() {
                Net.Said said = Net.talk(Badges.SERVER + "/gradients", "{}");
                if (said.ok()) learnSaved(said.body);
            }
        });
    }

    private static void learnSaved(String body) {
        try {
            JSONObject said = new JSONObject(body).optJSONObject("gradients");
            if (said == null) return;
            Map<String, int[]> next = new HashMap<String, int[]>();
            java.util.Iterator<String> keys = said.keys();
            while (keys.hasNext()) {
                String uid = keys.next();
                JSONObject one = said.optJSONObject(uid);
                JSONArray list = one == null ? null : one.optJSONArray("c");
                if (list == null || list.length() < 2) continue;
                int[] colours = new int[list.length()];
                for (int i = 0; i < colours.length; i++) colours[i] = colour(list.optString(i, ""));
                modes.put(colours, one.optInt("m", STILL));
                next.put(uid, colours);
            }
            saved = next;
        } catch (Throwable error) {
            Diary.note("looks: " + error);
        }
    }

    /** What this account has just saved or taken off, shown without waiting for the next reading. */
    static void own(String uid, int[] colours, int mode) {
        Map<String, int[]> next = new HashMap<String, int[]>(saved);
        if (colours == null) next.remove(uid);
        else {
            modes.put(colours, mode);
            next.put(uid, colours);
        }
        saved = next;
    }

    // ------------------------------------------------------ the mark a name carries

    private static char first() {
        return Badges.looksFirst();
    }

    /** The character that stands for this account's gradient, if it has one. */
    public static synchronized String mark(String uid) {
        if (uid == null || (of(uid) == null && NickFonts.of(uid) == null)) return "";
        for (int i = 0; i < taken; i++) {
            if (uid.equals(slots[i])) return String.valueOf((char) (first() + i));
        }
        if (taken == MOST) return "";
        slots[taken] = uid;
        return String.valueOf((char) (first() + taken++));
    }

    public static boolean isMark(char c) {
        return c >= first() && c < first() + MOST;
    }

    public static String font(char c) {
        int at = c - first();
        if (at < 0 || at >= taken) return null;
        return NickFonts.of(slots[at]);
    }

    public static int[] colours(char c) {
        int at = c - first();
        if (at < 0 || at >= taken) return null;
        int[] found = of(slots[at]);
        return found != null && found.length >= 2 ? found : null;
    }

    // ------------------------------------------------------------ the drawing

    /** A tag of its own, so nothing here is mistaken for another part's. */
    private static final int PAINTED = 0x4D61726C;

    /** A name in motion. It holds no view: the map's weak key must be the only way to it. */
    private static final class Moving {
        final int[] colours;
        final int mode;
        final float width;
        Shader shader;

        Moving(int[] colours, int mode, float width) {
            this.colours = colours;
            this.mode = mode;
            this.width = width;
        }
    }

    private static final java.util.WeakHashMap<TextView, Moving> moving = new java.util.WeakHashMap<TextView, Moving>();
    private static final android.os.Handler clock = new android.os.Handler(android.os.Looper.getMainLooper());
    private static boolean ticking;

    /** One clock for every moving name: twenty frames a second, and only for names on the screen. */
    private static final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = android.os.SystemClock.uptimeMillis();
            boolean seen = false;
            for (Map.Entry<TextView, Moving> one : moving.entrySet()) {
                TextView view = one.getKey();
                if (view == null || !view.isShown()) continue;
                seen = true;
                step(view, one.getValue(), now);
            }
            if (moving.isEmpty()) ticking = false;
            else clock.postDelayed(this, seen ? 50 : 500);
        }
    };

    private static void step(TextView view, Moving it, long now) {
        if (it.mode == PULSE) {
            float at = (now % (1200L * it.colours.length)) / 1200f;
            int from = it.colours[(int) at % it.colours.length];
            int to = it.colours[((int) at + 1) % it.colours.length];
            int mixed = (Integer) new android.animation.ArgbEvaluator().evaluate(at - (int) at, from, to);
            view.getPaint().setShader(new LinearGradient(0, 0, it.width, 0, mixed, mixed, Shader.TileMode.CLAMP));
        } else {
            float shift;
            if (it.shader == null) {
                int[] colours = it.colours;
                if (it.mode == FLOW) {
                    // the first colour again at the end, so the loop has no seam
                    colours = java.util.Arrays.copyOf(colours, colours.length + 1);
                    colours[colours.length - 1] = colours[0];
                }
                it.shader = new LinearGradient(0, 0, it.width, 0, colours, null,
                        it.mode == FLOW ? Shader.TileMode.REPEAT : Shader.TileMode.MIRROR);
            }
            if (it.mode == FLOW) shift = (now % 2500) / 2500f * it.width;
            else shift = (float) Math.sin(now / 600.0) * it.width * .5f;
            android.graphics.Matrix matrix = new android.graphics.Matrix();
            matrix.setTranslate(shift, 0);
            it.shader.setLocalMatrix(matrix);
            view.getPaint().setShader(it.shader);
        }
        view.invalidate();
    }

    public static void paint(TextView view, int[] colours) {
        paint(view, colours, view == null ? null : view.getText());
    }

    /** `text` is what the view is about to show: measured instead of what it shows now. */
    public static void paint(TextView view, int[] colours, CharSequence text) {
        if (view == null || colours == null || colours.length < 2) return;
        try {
            float width = view.getPaint().measureText(String.valueOf(text == null ? view.getText() : text));
            if (width <= 0) width = view.getWidth();
            if (width <= 0) return;
            view.getPaint().setShader(new LinearGradient(
                    0, 0, width, 0, colours, null, Shader.TileMode.CLAMP));
            view.setTag(PAINTED, Boolean.TRUE);
            moving.remove(view);
            if (modeOf(colours) != STILL && !DevicePerformance.light()) {
                moving.put(view, new Moving(colours, modeOf(colours), width));
                if (!ticking) {
                    ticking = true;
                    clock.post(tick);
                }
            }
            view.invalidate();
        } catch (Throwable ignored) {
        }
    }

    /**
     * Take a gradient off a view the mod painted earlier.
     *
     * Lists hand the same view to the next person down, so a gradient left on
     * one would follow somebody who never had it. Only views this painted are
     * touched, so TikTok's own shaders are left alone.
     */
    public static void clear(TextView view) {
        if (view == null) return;
        try {
            if (view.getTag(PAINTED) == null) return;
            view.getPaint().setShader(null);
            view.setTag(PAINTED, null);
            moving.remove(view);
        } catch (Throwable ignored) {
        }
    }
}
