package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Badges given by hand, kept by the KitsuneT Worker on Cloudflare (server/cloudflare).
 *
 * Everybody reads the list of who was given what, with no account and no
 * token. Only the owner writes it, and the Worker knows the owner by the key
 * their own account proof earned -- no GitHub token, nothing typed but a
 * TikTok username: the Worker finds the account's id on TikTok's own page.
 * Reading happens in the background into a cache, so screens never wait.
 */
final class CloudBadgeSync implements BadgeSyncService {

    static final CloudBadgeSync INSTANCE = new CloudBadgeSync();
    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());

    private static final String PREFS = "kitsunet_fox_grants";
    private static final String KEY_GRANTS = "grants";
    private static final String KEY_READ_AT = "read_at";
    private static final String KEY_JOURNAL = "journal";
    private static final long EVERY = 15L * 1000;

    /** Told how a write went, on the main thread. */
    interface Done {
        void done(boolean ok, String said);
    }

    private SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Every account's hand-given badges, as last read; asks again in the background when old. */
    synchronized Map<String, List<Record>> all() {
        Map<String, List<Record>> out = new LinkedHashMap<>();
        SharedPreferences p = prefs();
        if (p == null) return out;
        try {
            JSONObject grants = new JSONObject(p.getString(KEY_GRANTS, "{}"));
            for (Iterator<String> it = grants.keys(); it.hasNext(); ) {
                String uid = it.next();
                JSONArray list = grants.optJSONArray(uid);
                List<Record> records = new ArrayList<>();
                if (list != null) for (int i = 0; i < list.length(); i++) {
                    JSONObject one = list.optJSONObject(i);
                    if (one == null) continue;
                    records.add(new Record(uid, one.optString("id"), FoxBadge.Source.of(one.optString("source")),
                            one.optString("by"), one.optLong("at")));
                }
                out.put(uid, records);
            }
        } catch (Throwable ignored) {
        }
        if (System.currentTimeMillis() - p.getLong(KEY_READ_AT, 0) > EVERY) refresh();
        return out;
    }

    void refresh() {
        final SharedPreferences p = prefs();
        if (p == null) return;
        p.edit().putLong(KEY_READ_AT, System.currentTimeMillis()).apply();
        Net.away("fox grants", () -> {
            byte[] body = Net.bytes(CloudShown.URL_BASE + "/grants");
            if (body == null) return;
            try {
                JSONObject root = new JSONObject(new String(body, StandardCharsets.UTF_8));
                JSONObject grants = root.optJSONObject("grants");
                if (grants == null) return;
                p.edit().putString(KEY_GRANTS, grants.toString()).apply();
                Badges.refresh();
            } catch (Throwable error) {
                Diary.note("fox grants unreadable: " + error);
            }
        });
    }

    // ------------------------------------------------------------ BadgeSyncService

    /** The account's own choice is published by {@link CloudShown}; nothing to do here. */
    @Override
    public void publish(String uid, String shownId) {
    }

    @Override
    public String shownOf(String uid) {
        String shown = CloudShown.all().get(uid);
        return shown == null ? "" : shown;
    }

    @Override
    public List<Record> fetch(String uid) {
        List<Record> list = uid == null ? null : all().get(uid);
        return list == null ? new ArrayList<Record>() : list;
    }

    @Override
    public void grant(Record record) {
        write("/admin/grant", null, record.uid, record.id, record.source, null);
    }

    @Override
    public void revoke(String uid, String id, String by) {
        write("/admin/revoke", null, uid, id, FoxBadge.Source.GRANTED, null);
    }

    @Override
    public List<Entry> journal() {
        List<Entry> out = new ArrayList<>();
        SharedPreferences p = prefs();
        if (p == null) return out;
        try {
            JSONArray list = new JSONArray(p.getString(KEY_JOURNAL, "[]"));
            for (int i = 0; i < list.length(); i++) {
                JSONObject one = list.optJSONObject(i);
                if (one == null) continue;
                String who = one.optString("name");
                out.add(new Entry(one.optString("by"), who.length() > 0 ? "@" + who : one.optString("uid"),
                        one.optString("badge"), one.optString("action"),
                        FoxBadge.Source.of(one.optString("source")), one.optLong("at")));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    // ------------------------------------------------------------ the owner's writes

    /** Gives a badge to the account with this TikTok username. */
    void grantByName(String name, String badge, FoxBadge.Source source, Done done) {
        write("/admin/grant", name, null, badge, source, done);
    }

    /** Takes a badge back from the account with this TikTok username. */
    void revokeByName(String name, String badge, Done done) {
        write("/admin/revoke", name, null, badge, FoxBadge.Source.GRANTED, done);
    }

    /** Reads the journal again (owner only), then tells [then] on the main thread. */
    void readJournal(final Runnable then) {
        final String me = Account.id();
        final String token = Mine.token();
        if (me == null || token == null || token.length() == 0) return;
        Net.away("fox journal", () -> {
            try {
                JSONObject body = new JSONObject();
                body.put("uid", me);
                body.put("token", token);
                JSONObject said = post("/admin/journal", body);
                JSONArray list = said == null ? null : said.optJSONArray("journal");
                SharedPreferences p = prefs();
                if (list != null && p != null) p.edit().putString(KEY_JOURNAL, list.toString()).apply();
                if (then != null) MAIN.post(then);
            } catch (Throwable error) {
                Diary.note("fox journal: " + error);
            }
        });
    }

    private void write(final String path, final String name, final String target, final String badge,
                       final FoxBadge.Source source, final Done done) {
        final String me = Account.id();
        final String token = Mine.token();
        if (me == null || token == null || token.length() == 0) {
            answer(done, false, "Сначала подтвердите свой аккаунт: Значки → Подтвердить аккаунт");
            return;
        }
        Net.away("fox admin", () -> {
            try {
                JSONObject body = new JSONObject();
                body.put("uid", me);
                body.put("token", token);
                body.put("badge", badge);
                body.put("source", source.id);
                if (name != null) body.put("name", Proof.clean(name));
                if (target != null) body.put("target", target);
                HttpURLConnection link = open(path);
                try (OutputStream out = link.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = link.getResponseCode();
                String text = read(code / 100 == 2 ? link.getInputStream() : link.getErrorStream());
                link.disconnect();
                JSONObject said = text.length() == 0 ? new JSONObject() : new JSONObject(text);
                if (code / 100 != 2) {
                    String error = said.optString("error");
                    answer(done, false, "no such account".equals(error) ? "Такого аккаунта нет в TikTok"
                            : "prove the account first".equals(error) ? "Сначала подтвердите свой аккаунт"
                            : "only the owner gives badges".equals(error) ? "Значки выдаёт только владелец"
                            : "Не вышло: " + (error.length() > 0 ? error : "сервер ответил " + code));
                    return;
                }
                refresh();
                readJournal(null);
                answer(done, true, "/admin/grant".equals(path) ? "Значок выдан" : "Значок забран");
            } catch (Throwable error) {
                Diary.note("fox admin: " + error);
                answer(done, false, "Нет связи с сервером");
            }
        });
    }

    private static void answer(final Done done, final boolean ok, final String said) {
        if (done == null) {
            Screen.say(said);
            return;
        }
        MAIN.post(() -> done.done(ok, said));
    }

    private static JSONObject post(String path, JSONObject body) throws Exception {
        HttpURLConnection link = open(path);
        try (OutputStream out = link.getOutputStream()) {
            out.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = link.getResponseCode();
        String text = read(code / 100 == 2 ? link.getInputStream() : link.getErrorStream());
        link.disconnect();
        return code / 100 == 2 ? new JSONObject(text) : null;
    }

    private static HttpURLConnection open(String path) throws Exception {
        HttpURLConnection link = (HttpURLConnection) new URL(CloudShown.URL_BASE + path).openConnection();
        link.setRequestMethod("POST");
        link.setDoOutput(true);
        link.setConnectTimeout(15000);
        link.setReadTimeout(30000);
        link.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        return link;
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int got;
        while ((got = in.read(buffer)) != -1) out.write(buffer, 0, got);
        return out.toString("UTF-8");
    }
}
