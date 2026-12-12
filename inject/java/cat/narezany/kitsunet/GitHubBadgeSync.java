package cat.narezany.kitsunet;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The Fox badges' free "server": one file, fox.json, in the public
 * KitsuneT-badges repository on GitHub.
 *
 * Everybody reads it from raw.githubusercontent.com -- no account, no token,
 * nothing about the reader sent anywhere. Only the owner writes it, through
 * GitHub's API with their own token, kept on their phone by
 * {@link KitsuneAdmin}. Reading happens in the background into a cache, so
 * the screens never wait on the network.
 *
 * fox.json: {"grants": {uid: [{id, source, by, at}]}, "shown": {uid: id}, "journal": [{by, uid, id, action, source, at}]}
 *
 * An ordinary account has no token, so its own choice of badge is kept on the
 * device; others see it only for accounts the owner has written into "shown".
 */
final class GitHubBadgeSync implements BadgeSyncService {

    static final GitHubBadgeSync INSTANCE = new GitHubBadgeSync();

    static final String PATH = "fox.json";
    private static final String PREFS = "kitsunet_fox_github";
    private static final String KEY_CACHE = "cache";
    private static final String KEY_READ_AT = "read_at";
    private static final long EVERY = 5L * 60 * 1000;

    private static String raw() {
        return "https://raw.githubusercontent.com/" + KitsuneAdmin.REPO + "/" + KitsuneAdmin.BRANCH + "/" + PATH;
    }

    private static String api() {
        return "https://api.github.com/repos/" + KitsuneAdmin.REPO + "/contents/" + PATH + "?ref=" + KitsuneAdmin.BRANCH;
    }

    private SharedPreferences prefs() {
        Context context = Kitsune.context();
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The last copy of fox.json read; asks for a fresh one in the background when it is old. */
    private synchronized JSONObject cache() {
        SharedPreferences p = prefs();
        JSONObject out;
        try {
            out = new JSONObject(p == null ? "{}" : p.getString(KEY_CACHE, "{}"));
        } catch (Throwable ignored) {
            out = new JSONObject();
        }
        if (p != null && System.currentTimeMillis() - p.getLong(KEY_READ_AT, 0) > EVERY) refresh();
        return out;
    }

    private synchronized void store(JSONObject root) {
        SharedPreferences p = prefs();
        if (p != null) p.edit().putString(KEY_CACHE, root.toString()).apply();
    }

    /** Reads fox.json again, off the main thread, then lets the name drawing know. */
    void refresh() {
        final SharedPreferences p = prefs();
        if (p == null) return;
        p.edit().putLong(KEY_READ_AT, System.currentTimeMillis()).apply();
        Net.away("fox badges", () -> {
            byte[] body = Net.bytes(raw() + "?t=" + (System.currentTimeMillis() / EVERY));
            if (body == null) return;
            try {
                JSONObject root = new JSONObject(new String(body, StandardCharsets.UTF_8));
                store(root);
                Badges.refresh();
            } catch (Throwable error) {
                Diary.note("fox.json unreadable: " + error);
            }
        });
    }

    @Override
    public void publish(String uid, String shownId) {
        // only the owner can write; everyone else's choice stays on their device
        Context context = Kitsune.context();
        if (context == null || uid == null || uid.length() == 0) return;
        if (!FoxAdmin.allowed() || KitsuneAdmin.token(context).length() == 0) return;
        if (shownId == null) shownId = "";
        if (shownId.equals(shownOf(uid))) return;
        final String id = shownId;
        change(context, root -> root.getJSONObject("shown").put(uid, id), null);
    }

    /** Every account fox.json names a shown badge for: {uid: id}. */
    java.util.Map<String, String> allShown() {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        JSONObject shown = cache().optJSONObject("shown");
        if (shown == null) return out;
        for (java.util.Iterator<String> it = shown.keys(); it.hasNext(); ) {
            String uid = it.next();
            String id = shown.optString(uid, "");
            if (id.length() > 0) out.put(uid, id);
        }
        return out;
    }

    @Override
    public String shownOf(String uid) {
        JSONObject shown = cache().optJSONObject("shown");
        return shown == null || uid == null ? "" : shown.optString(uid, "");
    }

    @Override
    public List<Record> fetch(String uid) {
        List<Record> out = new ArrayList<>();
        JSONObject grants = cache().optJSONObject("grants");
        JSONArray list = grants == null || uid == null ? null : grants.optJSONArray(uid);
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            out.add(new Record(uid, one.optString("id"), FoxBadge.Source.of(one.optString("source")),
                    one.optString("by"), one.optLong("at")));
        }
        return out;
    }

    @Override
    public void grant(final Record record) {
        Context context = Kitsune.context();
        if (context == null) return;
        change(context, root -> {
            JSONObject grants = root.getJSONObject("grants");
            JSONArray list = grants.optJSONArray(record.uid);
            JSONArray kept = new JSONArray();
            if (list != null) for (int i = 0; i < list.length(); i++) {
                JSONObject one = list.optJSONObject(i);
                if (one != null && !record.id.equals(one.optString("id"))) kept.put(one);
            }
            JSONObject one = new JSONObject();
            one.put("id", record.id);
            one.put("source", record.source.id);
            one.put("by", record.by == null ? "" : record.by);
            one.put("at", record.at);
            kept.put(one);
            grants.put(record.uid, kept);
            // what others see beside the name: the granted badge, unless one is shown already
            JSONObject shown = root.getJSONObject("shown");
            if (shown.optString(record.uid, "").length() == 0) shown.put(record.uid, record.id);
            log(root, record.by, record.uid, record.id, "grant", record.source, record.at);
        }, "Значок выдан");
    }

    @Override
    public void revoke(final String uid, final String id, final String by) {
        Context context = Kitsune.context();
        if (context == null) return;
        change(context, root -> {
            JSONObject grants = root.getJSONObject("grants");
            JSONArray list = grants.optJSONArray(uid);
            if (list == null) return;
            JSONArray kept = new JSONArray();
            FoxBadge.Source had = FoxBadge.Source.GRANTED;
            for (int i = 0; i < list.length(); i++) {
                JSONObject one = list.optJSONObject(i);
                if (one == null) continue;
                if (id.equals(one.optString("id"))) had = FoxBadge.Source.of(one.optString("source"));
                else kept.put(one);
            }
            grants.put(uid, kept);
            log(root, by, uid, id, "revoke", had, System.currentTimeMillis());
        }, "Значок забран");
    }

    private static void log(JSONObject root, String by, String uid, String id, String action,
                            FoxBadge.Source source, long at) throws Exception {
        JSONArray journal = root.getJSONArray("journal");
        JSONObject one = new JSONObject();
        one.put("by", by == null ? "" : by);
        one.put("uid", uid);
        one.put("id", id);
        one.put("action", action);
        one.put("source", source.id);
        one.put("at", at);
        journal.put(one);
    }

    @Override
    public List<Entry> journal() {
        List<Entry> out = new ArrayList<>();
        JSONArray list = cache().optJSONArray("journal");
        if (list == null) return out;
        for (int i = list.length() - 1; i >= 0; i--) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            out.add(new Entry(one.optString("by"), one.optString("uid"), one.optString("id"),
                    one.optString("action"), FoxBadge.Source.of(one.optString("source")), one.optLong("at")));
        }
        return out;
    }

    // ------------------------------------------------------------ writing, owner only

    interface Change {
        void apply(JSONObject root) throws Exception;
    }

    /** Reads fox.json through the API, changes it and writes it back, off the main thread. */
    private void change(final Context context, final Change change, final String done) {
        final String token = KitsuneAdmin.token(context);
        if (token.length() == 0) {
            Screen.say("Нужен GitHub-токен владельца");
            return;
        }
        Net.away("fox.json write", () -> {
            try {
                HttpURLConnection get = open(api(), token);
                int code = get.getResponseCode();
                String body = "";
                String sha = null;
                if (code / 100 == 2) {
                    JSONObject said = new JSONObject(read(get.getInputStream()));
                    sha = said.optString("sha", null);
                    String content = said.optString("content", "").replace("\n", "");
                    if (content.length() > 0) body = new String(Base64.decode(content, Base64.DEFAULT), StandardCharsets.UTF_8);
                } else if (code != 404) {
                    throw new IOException("GitHub said " + code);
                }
                JSONObject root = body.trim().length() == 0 ? new JSONObject() : new JSONObject(body);
                if (root.optJSONObject("grants") == null) root.put("grants", new JSONObject());
                if (root.optJSONObject("shown") == null) root.put("shown", new JSONObject());
                if (root.optJSONArray("journal") == null) root.put("journal", new JSONArray());
                change.apply(root);

                JSONObject payload = new JSONObject();
                payload.put("message", "KitsuneT: Fox badges");
                payload.put("branch", KitsuneAdmin.BRANCH);
                payload.put("content", Base64.encodeToString(root.toString(2).getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
                if (sha != null) payload.put("sha", sha);
                HttpURLConnection put = open(api(), token);
                put.setRequestMethod("PUT");
                put.setDoOutput(true);
                put.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream out = put.getOutputStream()) {
                    out.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }
                int wrote = put.getResponseCode();
                if (wrote / 100 != 2) throw new IOException("GitHub said " + wrote + ": " + read(put.getErrorStream()));
                store(root);
                Badges.refresh();
                if (done != null) Screen.say(done);
            } catch (Throwable error) {
                Diary.note("fox.json write: " + error);
                Screen.say("Не удалось записать на GitHub: " + error.getMessage());
            }
        });
    }

    private static HttpURLConnection open(String url, String token) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        return connection;
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int got;
        while ((got = in.read(buffer)) != -1) out.write(buffer, 0, got);
        return out.toString("UTF-8");
    }
}
