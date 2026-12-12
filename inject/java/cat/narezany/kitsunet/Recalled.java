package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A message somebody took back stays in the chat, faded.
 *
 * TikTok does not delete anything when a message is recalled: the text stays in its database, and
 * the only thing that happens is that the message gets marked, after which every screen shows
 * "unsent a message" instead. So the mark is simply not put on. One call does that, in the updater
 * that handles the server's recall command, and it comes here first. The message then stays what
 * it was, everywhere, and the mod remembers its id to draw it faded.
 *
 * Only other people's messages: what you take back yourself goes the normal way, so that "Unsend"
 * and editing a sent message keep working.
 */
public final class Recalled {

    private Recalled() {}

    static final String KEY = "keep_recalled";
    private static final String STORE = "kitsunet_recalled";
    private static final int MOST = 4000;

    private static final String LOG = "kitsunet_recalled_log";
    private static final int LOG_MOST = 500;
    private static final int FADED_ROW = 0x7e0c0381, WATCHED_ROW = 0x7e0c0383;

    private static volatile Boolean on;
    private static Map<String, Long> kept;
    private static final Map<View, String> rows = new WeakHashMap<>();
    private static Method recall;

    static boolean enabled() {
        Boolean known = on;
        if (known != null) return known;
        Context context = Kitsune.context();
        boolean value = context == null || context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true);
        on = value;
        return value;
    }

    static final String KEY_ALPHA = "recalled_alpha";
    private static volatile int alphaPercent = -1;

    /** How visible a deleted message is, 20..100 percent. */
    static int alphaPercent() {
        int known = alphaPercent;
        if (known >= 0) return known;
        Context context = Kitsune.context();
        known = context == null ? 70 : context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).getInt(KEY_ALPHA, 70);
        alphaPercent = known;
        return known;
    }

    static void setAlphaPercent(int percent) {
        alphaPercent = Math.max(20, Math.min(100, percent));
        Context context = Kitsune.context();
        if (context != null) context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_ALPHA, alphaPercent).apply();
    }

    private static float faded() {
        return alphaPercent() / 100f;
    }

    static void setEnabled(boolean value) {
        on = value;
        decided.clear();
        Context context = Kitsune.context();
        if (context != null) context.getSharedPreferences(Kitsune.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply();
    }

    private static SharedPreferences store() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    private static synchronized Map<String, Long> kept() {
        if (kept != null) return kept;
        Map<String, Long> out = new HashMap<>();
        SharedPreferences store = store();
        if (store != null) for (Map.Entry<String, ?> one : store.getAll().entrySet())
            if (one.getValue() instanceof Long) out.put(one.getKey(), (Long) one.getValue());
        kept = out;
        return out;
    }

    /** Messages already looked at by hide(): asked on every draw, decided once. */
    private static final Map<String, Boolean> decided = java.util.Collections.synchronizedMap(new HashMap<String, Boolean>());

    /**
     * Where the build sends a message's isRecalled() when it would say yes. True keeps the
     * message as it was: somebody else's, with its text still on the phone. The first time,
     * it is remembered, put in the journal and marked in the chat.
     */
    public static boolean hide(Object message) {
        try {
            if (message == null || !enabled()) return false;
            String uuid = NativeRead.string(NativeRead.get(message, "getUuid"));
            if (uuid.length() == 0) return false;
            Boolean known = decided.get(uuid);
            if (known != null) return known;
            String own = Account.liveId();
            if (own == null || own.length() == 0) own = Account.id();
            if (own == null || own.length() == 0) return false;  // asked again once signed in
            String sender = String.valueOf(NativeRead.number(NativeRead.get(message, "getSender")));
            boolean keep;
            if (own.equals(sender)) {
                keep = false;
                Diary.note("recalled: let through, it is my own message");
            } else if (NativeRead.string(NativeRead.get(message, "getContent")).length() == 0) {
                keep = false;
                Diary.note("recalled: let through, this phone never had its text");
            } else {
                keep = true;
                if (!kept().containsKey(uuid)) {
                    Diary.note("recalled: kept " + uuid);
                    remember(uuid);
                    log(uuid, message);
                }
            }
            decided.put(uuid, keep);
            return keep;
        } catch (Throwable error) {
            Diary.note("recalled flag: " + error);
            return false;
        }
    }

    /** Where the build sends the updater's call: the message, who took it back, and what to run after. */
    public static void arrived(Object domain, Object message, String recaller, Object after) throws Throwable {
        try {
            Diary.note("recalled: a recall came in, by " + recaller + (enabled() ? "" : " (keeping is off)"));
            if (enabled() && holdBack(message, recaller)) return;
        } catch (Throwable error) {
            Diary.note("recalled: " + error);
        }
        original(domain, message, recaller, after);
    }

    private static boolean holdBack(Object message, String recaller) {
        // the id kept on disk: a recall can arrive before anything has asked who is signed in
        // the account open now first: with two accounts on one phone the one kept on disk can be the other
        String own = Account.liveId();
        if (own == null || own.length() == 0) own = Account.id();
        String sender = String.valueOf(NativeRead.number(NativeRead.get(message, "getSender")));
        if (own == null || own.length() == 0) { Diary.note("recalled: let through, not signed in yet"); return false; }
        if (own.equals(recaller) || own.equals(sender)) { Diary.note("recalled: let through, it is my own message"); return false; }
        String uuid = NativeRead.string(NativeRead.get(message, "getUuid"));
        // nothing was kept of it (a message this phone never had in full): let TikTok say so
        if (uuid.length() == 0 || NativeRead.string(NativeRead.get(message, "getContent")).length() == 0) {
            Diary.note("recalled: let through, this phone never had its text");
            return false;
        }
        Diary.note("recalled: kept " + uuid);
        remember(uuid);
        log(uuid, message);
        return true;
    }

    private static void remember(String uuid) {
        long now = System.currentTimeMillis();
        Map<String, Long> known = kept();
        synchronized (Recalled.class) {
            known.put(uuid, now);
            SharedPreferences store = store();
            if (store != null) {
                SharedPreferences.Editor edit = store.edit().putLong(uuid, now);
                if (known.size() > MOST) {
                    List<Map.Entry<String, Long>> old = new ArrayList<>(known.entrySet());
                    java.util.Collections.sort(old, (a, b) -> Long.compare(a.getValue(), b.getValue()));
                    for (int i = 0; i < old.size() - MOST; i++) { known.remove(old.get(i).getKey()); edit.remove(old.get(i).getKey()); }
                }
                edit.apply();
            }
        }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            List<View> showing = new ArrayList<>();
            synchronized (rows) {
                for (Map.Entry<View, String> row : rows.entrySet()) if (uuid.equals(row.getValue()) && row.getKey() != null) showing.add(row.getKey());
            }
            for (View row : showing) { fade(row); mark(row, uuid); }
        });
    }

    // ------------------------------------------------------------------ the journal

    /** One taken-back message, kept: what it said, who sent it, when it was sent and taken back. */
    static final class Entry {
        final String uuid, text, sender, chat;
        final long sent, gone;
        Entry(String uuid, String text, String sender, String chat, long sent, long gone) {
            this.uuid = uuid; this.text = text; this.sender = sender; this.chat = chat; this.sent = sent; this.gone = gone;
        }
    }

    /** The words of a message: TikTok keeps its content as JSON, with the text under "text". */
    static String words(String content) {
        if (content == null || content.length() == 0) return "";
        try {
            org.json.JSONObject o = new org.json.JSONObject(content);
            String text = o.optString("text", "");
            if (text.length() > 0) return text;
            if (o.has("url") || o.has("resource_url") || o.has("cover_url")) return "[вложение]";
            if (o.has("itemId") || o.has("item_id") || o.has("aweme_id")) return "[видео]";
            if (o.has("sticker_id") || o.has("display_name")) return "[стикер]";
            return "[сообщение]";
        } catch (Throwable notJson) {
            return content;
        }
    }

    private static void log(String uuid, Object message) {
        try {
            Context context = Kitsune.context();
            if (context == null) return;
            String text = words(NativeRead.string(NativeRead.get(message, "getContent")));
            String sender = String.valueOf(NativeRead.number(NativeRead.get(message, "getSender")));
            String chat = "";
            try { chat = NativeRead.string(NativeRead.get(message, "getConversationId")); } catch (Throwable ignored) { }
            long sent = NativeRead.number(NativeRead.get(message, "getCreatedAt"));
            if (sent > 0 && sent < 100000000000L) sent *= 1000;  // seconds or milliseconds, whichever it was
            synchronized (Recalled.class) {
                SharedPreferences store = context.getSharedPreferences(LOG, Context.MODE_PRIVATE);
                org.json.JSONArray all = new org.json.JSONArray(store.getString("all", "[]"));
                org.json.JSONObject one = new org.json.JSONObject();
                one.put("u", uuid).put("t", text).put("s", sender).put("c", chat).put("at", sent).put("gone", System.currentTimeMillis());
                org.json.JSONArray next = new org.json.JSONArray();
                next.put(one);
                for (int i = 0; i < all.length() && next.length() < LOG_MOST; i++) next.put(all.get(i));
                store.edit().putString("all", next.toString()).apply();
            }
        } catch (Throwable error) {
            Diary.note("recalled log: " + error);
        }
    }

    /** Every message kept, newest taken back first. */
    static synchronized List<Entry> journal() {
        List<Entry> out = new ArrayList<>();
        Context context = Kitsune.context();
        if (context == null) return out;
        try {
            org.json.JSONArray all = new org.json.JSONArray(context.getSharedPreferences(LOG, Context.MODE_PRIVATE).getString("all", "[]"));
            for (int i = 0; i < all.length(); i++) {
                org.json.JSONObject o = all.getJSONObject(i);
                out.add(new Entry(o.optString("u"), o.optString("t"), o.optString("s"), o.optString("c"), o.optLong("at"), o.optLong("gone")));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    static synchronized void clearJournal() {
        Context context = Kitsune.context();
        if (context != null) context.getSharedPreferences(LOG, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static long goneAt(String uuid) {
        Long at = kept().get(uuid);
        return at == null ? 0 : at;
    }

    /** The mark on a taken-back message: a small red pill, top right of the row, "удалено" and when. */
    private static final class Mark extends android.graphics.drawable.Drawable {
        final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        final android.graphics.Paint ink = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        final android.graphics.RectF box = new android.graphics.RectF();
        String words = "";
        final float d;
        Mark(float density) {
            d = density;
            fill.setColor(0xE6D7263D);
            ink.setColor(0xFFFFFFFF);
            ink.setTextSize(10.5f * d);
            ink.setFakeBoldText(true);
        }
        float wide() { return ink.measureText(words) + 14f * d; }
        @Override public void draw(android.graphics.Canvas canvas) {
            box.set(getBounds());
            canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, fill);
            android.graphics.Paint.FontMetrics m = ink.getFontMetrics();
            canvas.drawText(words, box.left + 7f * d, box.centerY() - (m.ascent + m.descent) / 2f, ink);
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(android.graphics.ColorFilter filter) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static final int MARK = 0x7e0c0385;

    private static void mark(final View row, String uuid) {
        Object held = row.getTag(MARK);
        Mark mark;
        if (held instanceof Mark) {
            mark = (Mark) held;
        } else {
            mark = new Mark(row.getResources().getDisplayMetrics().density);
            row.setTag(MARK, mark);
            final Mark fixed = mark;
            row.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> place(v, fixed));
        }
        long at = goneAt(uuid);
        mark.words = "\uD83D\uDDD1 удалено" + (at > 0 ? " " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(at)) : "");
        row.getOverlay().remove(mark);
        row.getOverlay().add(mark);
        place(row, mark);
    }

    private static void place(View row, Mark mark) {
        if (row.getTag(FADED_ROW) == null) return;
        float d = mark.d;
        int w = Math.round(mark.wide()), h = Math.round(18 * d), right = row.getWidth() - Math.round(12 * d);
        mark.setBounds(right - w, Math.round(2 * d), right, Math.round(2 * d) + h);
        row.invalidate();
    }

    private static void unmark(View row) {
        Object held = row.getTag(MARK);
        if (held instanceof Mark) row.getOverlay().remove((Mark) held);
    }

    /**
     * Faded for as long as the row shows this message. Setting the alpha once isn't enough: the list
     * animates its rows whenever anything in it changes and ends each animation with alpha 1, and
     * nothing tells this that it did. So a faded row looks at itself before every frame it's drawn.
     */
    private static void fade(final View row) {
        row.setTag(FADED_ROW, Boolean.TRUE);
        row.setAlpha(faded());
        if (row.getTag(WATCHED_ROW) != null) return;
        row.setTag(WATCHED_ROW, Boolean.TRUE);
        row.getViewTreeObserver().addOnPreDrawListener(() -> {
            if (row.getTag(FADED_ROW) != null && row.getAlpha() != faded()) row.setAlpha(faded());
            return true;
        });
    }

    private static void original(Object domain, Object message, String recaller, Object after) throws Throwable {
        Method known = recall;
        if (known == null) {
            for (Method one : domain.getClass().getMethods()) {
                if (one.getName().equals("LLJJIJI") && one.getParameterTypes().length == 3) { known = one; break; }
            }
            if (known == null) throw new NoSuchMethodException("recall on " + domain.getClass());
            known.setAccessible(true);
            recall = known;
        }
        try {
            known.invoke(domain, message, recaller, after);
        } catch (java.lang.reflect.InvocationTargetException error) {
            throw error.getCause() == null ? error : error.getCause();
        }
    }

    /** A row of the chat was given its message: faded if it's one that was taken back. */
    static void bound(View row, Object message) {
        try {
            String uuid = NativeRead.string(NativeRead.get(message, "getUuid"));
            synchronized (rows) { rows.put(row, uuid); }
            if (kept().containsKey(uuid)) {
                fade(row);
                mark(row, uuid);
            } else if (row.getTag(FADED_ROW) != null) {
                // the list reuses rows: this one has somebody else's message now
                row.setTag(FADED_ROW, null);
                row.setAlpha(1f);
                unmark(row);
            }
        } catch (Throwable error) {
            Diary.note("recalled row: " + error);
        }
    }

    static int count() { return kept().size(); }
}
