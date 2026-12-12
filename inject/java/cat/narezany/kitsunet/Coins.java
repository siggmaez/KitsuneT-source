package cat.narezany.kitsunet;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Coins {
    private Coins() {}

    interface Got {
        void got(JSONObject state, String trouble);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<JSONObject> queue = new ArrayList<>();
    private static String aid;
    private static Object post;
    private static long since;
    private static long watched;
    private static boolean likedBefore, comments, foreground = true;
    private static long lastSent;
    private static volatile boolean sending;
    private static volatile int balance = -1;

    static int balance() {
        return balance;
    }

    static void know(org.json.JSONObject answer) {
        if (answer != null && answer.has("balance")) balance = answer.optInt("balance", balance);
    }

    static boolean on() {
        return Goodies.on();
    }

    private static boolean liked(Object model) {
        if (model == null) return false;
        Object digged = NativeRead.get(model, "isUserDigged");
        if (digged instanceof Boolean) return (Boolean) digged;
        return NativeRead.number(NativeRead.get(model, "getUserDigg")) == 1;
    }

    static synchronized void video(String next, Object model) {
        if (!on() || next == null || next.isEmpty()) return;
        if (next.equals(aid)) {
            post = model;
            return;
        }
        finish();
        aid = next;
        post = model;
        watched = 0;
        since = foreground ? SystemClock.elapsedRealtime() : 0;
        likedBefore = liked(model);
        comments = false;
    }

    static synchronized void commentsSeen() {
        if (aid != null) comments = true;
    }

    static synchronized void paused() {
        foreground = false;
        if (since > 0) {
            watched += SystemClock.elapsedRealtime() - since;
            since = 0;
        }
        flush(true);
    }

    static synchronized void resumed() {
        foreground = true;
        if (aid != null && since == 0) since = SystemClock.elapsedRealtime();
    }

    private static void finish() {
        if (aid == null) return;
        long total = watched + (since > 0 ? SystemClock.elapsedRealtime() - since : 0);
        int seconds = (int) Math.min(600, total / 1000);
        try {
            if (seconds >= 5) queue.add(new JSONObject().put("k", "w").put("a", aid).put("s", seconds));
            if (seconds >= 5 && !likedBefore && liked(post)) queue.add(new JSONObject().put("k", "l").put("a", aid));
            if (seconds >= 5 && comments) queue.add(new JSONObject().put("k", "c").put("a", aid));
        } catch (Throwable ignored) {
        }
        while (queue.size() > 400) queue.remove(0);
        aid = null;
        post = null;
        flush(false);
    }

    private static void flush(boolean now) {
        if (queue.isEmpty() || sending) return;
        long gap = SystemClock.elapsedRealtime() - lastSent;
        if (!now && gap < 60_000L) return;
        if (gap < 16_000L) return;
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token.isEmpty()) return;
        final List<JSONObject> batch = new ArrayList<>(queue.subList(0, Math.min(120, queue.size())));
        sending = true;
        lastSent = SystemClock.elapsedRealtime();
        Net.away("coins report", () -> {
            boolean ok = false;
            try {
                JSONArray events = new JSONArray();
                for (JSONObject one : batch) events.put(one);
                Net.Said said = Net.talk(Badges.SERVER + "/coins/report",
                        new JSONObject().put("uid", uid).put("token", token).put("events", events).toString());
                if (said.ok()) {
                    ok = true;
                    JSONObject answer = new JSONObject(said.body);
                    balance = answer.optInt("balance", balance);
                    MAIN.post(CoinsScreen::shown);
                    JSONArray got = answer.optJSONArray("got");
                } else if (said.code == 400 || said.code == 403) ok = true;
            } catch (Throwable error) {
                Diary.note("coins report: " + error);
            } finally {
                synchronized (Coins.class) {
                    if (ok) queue.removeAll(batch);
                    sending = false;
                }
            }
        });
    }

    static void state(final Got then) {
        post("/coins/state", body -> body.put("lang", java.util.Locale.getDefault().getLanguage()), (answer, trouble) -> {
            if (answer != null) balance = answer.optInt("balance", balance);
            then.got(answer, trouble);
        });
    }

    static void convert(String type, String id, final Got then) {
        post("/coins/convert", body -> body.put("type", type).put("id", id), (answer, trouble) -> {
            if (answer != null) {
                balance = answer.optInt("balance", balance);
                Mine.ask(null);
                Badges.refresh();
            }
            then.got(answer, trouble);
        });
    }

    static void tap(final org.json.JSONArray events, final Got then) {
        post("/coins/tap", body -> body.put("events", events), (answer, trouble) -> {
            if (answer != null) balance = answer.optInt("balance", balance);
            then.got(answer, trouble);
        });
    }

    static void buy(final int offer, final int price, final Got then) {
        post("/coins/buy", body -> body.put("offer", offer).put("price", price), (answer, trouble) -> {
            if (answer != null) {
                balance = answer.optInt("balance", balance);
                Mine.ask(null);
                Badges.refresh();
            }
            then.got(answer, trouble);
        });
    }

    interface Fill {
        void fill(JSONObject body) throws Exception;
    }

    static void post(final String path, final Fill fill, final Got then) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token.isEmpty()) {
            MAIN.post(() -> then.got(null, Mine.PROVE));
            return;
        }
        Net.away("coins post", () -> {
            JSONObject result = null;
            String trouble = Local.of("Не получилось, попробуй позже");
            try {
                JSONObject body = new JSONObject().put("uid", uid).put("token", token);
                fill.fill(body);
                Net.Said said = Net.talk(Badges.SERVER + path, body.toString());
                if (said.ok()) result = new JSONObject(said.body);
                else if (Mine.asksForProof(said)) trouble = Mine.PROVE;
                else if (said.code == 402) trouble = Local.of("Не хватает китсу-коинов");
                else if (said.code == 410) trouble = Local.of("Подарки этого вида закончились");
                else if (said.code == 409 && path.endsWith("/buy")) trouble = Local.of("Уже есть или цена изменилась");
                else if (said.code == 409) trouble = Local.of("Уже улучшен");
                else if (said.code == 429) trouble = Local.of("Подожди немного и попробуй ещё раз");
                else if (said.code == 403) trouble = Local.of("Это нельзя");
            } catch (Throwable error) {
                Diary.note("coins " + path + ": " + error);
            }
            final JSONObject done = result;
            final String words = trouble;
            MAIN.post(() -> then.got(done, done == null ? words : null));
        });
    }
}
